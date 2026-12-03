const crypto = require('crypto');

const SESSION_TTL_MS = 24 * 60 * 60 * 1000; // 24 giờ
const SESSION_SECRET =
  process.env.AUTH_SESSION_SECRET && process.env.AUTH_SESSION_SECRET.trim().length >= 16
    ? process.env.AUTH_SESSION_SECRET.trim()
    : crypto.randomBytes(32).toString('hex');

const EMAIL_REGEX = /^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;
const PHONE_DIGITS_REGEX = /^\+?[0-9]{9,15}$/;

function normalizeEmail(email) {
  return String(email || '').trim().toLowerCase();
}

function validateName(name) {
  const trimmed = String(name || '').trim();
  if (!trimmed) return 'Vui lòng nhập họ và tên';
  if (trimmed.length < 2) return 'Họ và tên phải có ít nhất 2 ký tự';
  if (trimmed.length > 80) return 'Họ và tên quá dài (tối đa 80 ký tự)';
  return null;
}

function validateEmail(email, allowAdminAlias = false) {
  const normalized = normalizeEmail(email);
  if (!normalized) return 'Vui lòng nhập email tài khoản';
  if (allowAdminAlias && normalized === 'admin') return null;
  if (!EMAIL_REGEX.test(normalized)) return 'Email không đúng định dạng';
  return null;
}

function validatePhone(phone) {
  const trimmed = String(phone || '').trim();
  if (!trimmed) return null; // Số điện thoại có thể để trống khi đăng ký nhanh
  const compact = trimmed.replace(/[ .()-]/g, '');
  if (!PHONE_DIGITS_REGEX.test(compact)) {
    return 'Số điện thoại không hợp lệ (9-15 chữ số)';
  }
  return null;
}

function validatePassword(password, fieldLabel = 'Mật khẩu') {
  const raw = String(password || '');
  if (!raw.trim()) return `Vui lòng nhập ${fieldLabel.toLowerCase()}`;
  if (raw.length < 6) return `${fieldLabel} phải có ít nhất 6 ký tự`;
  if (raw.length > 64) return `${fieldLabel} tối đa 64 ký tự`;
  if (raw !== raw.trim()) return `${fieldLabel} không được chứa khoảng trắng ở đầu hoặc cuối`;
  return null;
}

function hashPassword(plainPassword) {
  const salt = crypto.randomBytes(16).toString('hex');
  const derived = crypto.scryptSync(String(plainPassword), salt, 64).toString('hex');
  return `scrypt$${salt}$${derived}`;
}

function timingSafeStringEqual(a, b) {
  const hashA = crypto.createHash('sha256').update(String(a)).digest();
  const hashB = crypto.createHash('sha256').update(String(b)).digest();
  return crypto.timingSafeEqual(hashA, hashB);
}

/**
 * Xác thực mật khẩu theo hash scrypt; hỗ trợ chuyển đổi an toàn
 * cho dữ liệu demo cũ còn lưu plaintext trong db.json.
 */
function verifyPassword(plainPassword, user) {
  if (!user || typeof plainPassword !== 'string' || plainPassword.length === 0) {
    return { valid: false, needsMigration: false };
  }

  if (typeof user.passwordHash === 'string' && user.passwordHash.startsWith('scrypt$')) {
    const parts = user.passwordHash.split('$');
    if (parts.length !== 3) return { valid: false, needsMigration: false };
    const [, salt, storedHex] = parts;
    try {
      const derived = crypto.scryptSync(plainPassword, salt, 64);
      const storedBuf = Buffer.from(storedHex, 'hex');
      if (derived.length !== storedBuf.length) {
        return { valid: false, needsMigration: false };
      }
      return { valid: crypto.timingSafeEqual(derived, storedBuf), needsMigration: false };
    } catch {
      return { valid: false, needsMigration: false };
    }
  }

  // Tương thích ngược với tài khoản seed cũ của nhóm trong db.json (tự động nâng cấp lên scrypt)
  if (typeof user.password === 'string' && user.password.length > 0) {
    const valid = timingSafeStringEqual(plainPassword, user.password);
    return { valid, needsMigration: valid };
  }

  return { valid: false, needsMigration: false };
}

function migrateLegacyUsers(users) {
  let changed = false;
  if (!Array.isArray(users)) return false;
  for (const user of users) {
    if (user && typeof user.password === 'string' && user.password.length > 0) {
      if (!user.passwordHash) {
        user.passwordHash = hashPassword(user.password);
      }
      delete user.password;
      changed = true;
    }
  }
  return changed;
}

function sanitizeUser(user) {
  if (!user) return null;
  return {
    name: user.name || 'Khách hàng',
    email: user.email || '',
    phone: user.phone || '',
    role: user.role === 'ADMIN' ? 'ADMIN' : 'CUSTOMER',
    address: user.address || ''
  };
}

function createSessionStore() {
  const activeSessions = new Map();

  function signPayload(payloadB64) {
    return crypto
      .createHmac('sha256', SESSION_SECRET)
      .update(payloadB64)
      .digest('base64url');
  }

  function issueToken(user) {
    const sid = crypto.randomBytes(18).toString('hex');
    const now = Date.now();
    const exp = now + SESSION_TTL_MS;
    const email = normalizeEmail(user.email);
    const role = user.role === 'ADMIN' ? 'ADMIN' : 'CUSTOMER';

    const payload = { sid, email, role, iat: now, exp };
    const payloadB64 = Buffer.from(JSON.stringify(payload), 'utf8').toString('base64url');
    const signature = signPayload(payloadB64);
    const token = `${payloadB64}.${signature}`;

    activeSessions.set(sid, { sid, email, role, exp });
    return { token, sid, expiresAt: exp };
  }

  function extractBearerToken(authHeader) {
    if (typeof authHeader !== 'string') return null;
    const match = authHeader.trim().match(/^Bearer\s+(.+)$/i);
    return match ? match[1].trim() : null;
  }

  function verifyAuthHeader(authHeader, users) {
    const token = extractBearerToken(authHeader);
    if (!token) {
      return { ok: false, status: 401, message: 'Vui lòng đăng nhập để tiếp tục!' };
    }

    const parts = token.split('.');
    if (parts.length !== 2) {
      return { ok: false, status: 401, message: 'Phiên đăng nhập không hợp lệ!' };
    }

    const [payloadB64, signature] = parts;
    const expectedSig = signPayload(payloadB64);
    if (!timingSafeStringEqual(signature, expectedSig)) {
      return { ok: false, status: 401, message: 'Phiên đăng nhập không hợp lệ!' };
    }

    let payload;
    try {
      payload = JSON.parse(Buffer.from(payloadB64, 'base64url').toString('utf8'));
    } catch {
      return { ok: false, status: 401, message: 'Phiên đăng nhập bị lỗi!' };
    }

    if (!payload || !payload.sid || !payload.email || !payload.exp) {
      return { ok: false, status: 401, message: 'Phiên đăng nhập không hợp lệ!' };
    }

    const session = activeSessions.get(payload.sid);
    if (!session || session.exp < Date.now() || payload.exp < Date.now()) {
      activeSessions.delete(payload.sid);
      return { ok: false, status: 401, message: 'Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại!' };
    }

    const user = Array.isArray(users)
      ? users.find((u) => normalizeEmail(u.email) === session.email)
      : null;

    if (!user) {
      activeSessions.delete(payload.sid);
      return { ok: false, status: 401, message: 'Tài khoản không còn tồn tại!' };
    }

    return {
      ok: true,
      sid: session.sid,
      email: session.email,
      role: user.role === 'ADMIN' ? 'ADMIN' : 'CUSTOMER',
      expiresAt: session.exp,
      user
    };
  }

  function revokeAuthHeader(authHeader) {
    const token = extractBearerToken(authHeader);
    if (!token) return false;
    const parts = token.split('.');
    if (parts.length !== 2) return false;
    try {
      const payload = JSON.parse(Buffer.from(parts[0], 'base64url').toString('utf8'));
      if (payload && payload.sid) {
        return activeSessions.delete(payload.sid);
      }
    } catch {
      // ignore malformed token on logout
    }
    return false;
  }

  function revokeAllForEmail(email, keepSid = null) {
    const normalized = normalizeEmail(email);
    for (const [sid, session] of activeSessions.entries()) {
      if (session.email === normalized && sid !== keepSid) {
        activeSessions.delete(sid);
      }
    }
  }

  return {
    issueToken,
    verifyAuthHeader,
    revokeAuthHeader,
    revokeAllForEmail
  };
}

module.exports = {
  normalizeEmail,
  validateName,
  validateEmail,
  validatePhone,
  validatePassword,
  hashPassword,
  verifyPassword,
  migrateLegacyUsers,
  sanitizeUser,
  createSessionStore
};
