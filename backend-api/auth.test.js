const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');

const tempDir = fs.mkdtempSync(path.join(os.tmpdir(), 'freshcut-auth-test-'));
const tempDbPath = path.join(tempDir, 'db.json');
fs.copyFileSync(path.join(__dirname, 'db.json'), tempDbPath);

process.env.DB_FILE = tempDbPath;
process.env.PORT = '0';

const { server } = require('./server');

let baseUrl = '';

async function reqJson(method, endpoint, body, token) {
  const headers = { 'Content-Type': 'application/json' };
  if (token) headers.Authorization = `Bearer ${token}`;
  const res = await fetch(`${baseUrl}${endpoint}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined
  });
  const data = await res.json();
  return { status: res.status, data, headers: res.headers };
}

test.before(async () => {
  await new Promise((resolve) => {
    server.listen(0, '127.0.0.1', () => {
      const addr = server.address();
      baseUrl = `http://127.0.0.1:${addr.port}`;
      resolve();
    });
  });
});

test.after(async () => {
  await new Promise((resolve) => server.close(resolve));
  fs.rmSync(tempDir, { recursive: true, force: true });
});

test('1. Login: valid customer succeeds, returns token & sanitized user without password', async () => {
  const res = await reqJson('POST', '/api/auth/login', {
    email: 'buu@foodapp.vn',
    password: '123456'
  });
  assert.equal(res.status, 200);
  assert.equal(res.data.success, true);
  assert.equal(res.data.role, 'CUSTOMER');
  assert.ok(typeof res.data.token === 'string' && res.data.token.length > 20);
  assert.equal(res.data.user.email, 'buu@foodapp.vn');
  assert.equal(res.data.user.password, undefined);
  assert.equal(res.data.user.passwordHash, undefined);

  // Verify db.json migrated away from plaintext passwords
  const storedDb = JSON.parse(fs.readFileSync(tempDbPath, 'utf8'));
  for (const u of storedDb.users) {
    assert.equal(u.password, undefined, 'Plaintext password must not remain in db.json');
    assert.ok(u.passwordHash && u.passwordHash.startsWith('scrypt$'));
  }
});

test('2. Login: wrong password, unregistered email, and empty fields are rejected', async () => {
  const wrongPass = await reqJson('POST', '/api/auth/login', {
    email: 'buu@foodapp.vn',
    password: 'wrongpassword'
  });
  assert.equal(wrongPass.status, 401);
  assert.equal(wrongPass.data.success, false);

  const unknownUser = await reqJson('POST', '/api/auth/login', {
    email: 'khongtontai@example.com',
    password: '123456'
  });
  assert.equal(unknownUser.status, 401);
  assert.equal(unknownUser.data.success, false);

  const emptyEmail = await reqJson('POST', '/api/auth/login', {
    email: '',
    password: '123456'
  });
  assert.equal(emptyEmail.status, 400);

  const emptyPass = await reqJson('POST', '/api/auth/login', {
    email: 'buu@foodapp.vn',
    password: ''
  });
  assert.equal(emptyPass.status, 400);
});

test('3. Login: Admin succeeds with valid credentials and fails with wrong password', async () => {
  const badAdmin = await reqJson('POST', '/api/auth/login', {
    email: 'admin@fruit.vn',
    password: 'wrong'
  });
  assert.equal(badAdmin.status, 401);

  const goodAdmin = await reqJson('POST', '/api/auth/login', {
    email: 'admin@fruit.vn',
    password: 'admin123'
  });
  assert.equal(goodAdmin.status, 200);
  assert.equal(goodAdmin.data.role, 'ADMIN');
  assert.ok(goodAdmin.data.token);

  const me = await reqJson('GET', '/api/auth/me', undefined, goodAdmin.data.token);
  assert.equal(me.status, 200);
  assert.equal(me.data.role, 'ADMIN');
  assert.ok(typeof me.data.expiresAt === 'number' && me.data.expiresAt > Date.now());

  const meNoToken = await reqJson('GET', '/api/auth/me');
  assert.equal(meNoToken.status, 401);

  const meTampered = await reqJson('GET', '/api/auth/me', undefined, `${goodAdmin.data.token}tampered`);
  assert.equal(meTampered.status, 401);
});

test('4. Register: validates inputs, blocks duplicates & role escalation, persists hashed user', async () => {
  const invalidEmail = await reqJson('POST', '/api/auth/register', {
    name: 'Nguyen Van A',
    email: 'sai-dinh-dang',
    phone: '0901234567',
    password: 'password123'
  });
  assert.equal(invalidEmail.status, 400);

  const missingName = await reqJson('POST', '/api/auth/register', {
    name: '',
    email: 'newuser@example.com',
    phone: '0901234567',
    password: 'password123'
  });
  assert.equal(missingName.status, 400);

  const badPhone = await reqJson('POST', '/api/auth/register', {
    name: 'Nguyen Van A',
    email: 'newuser@example.com',
    phone: '123',
    password: 'password123'
  });
  assert.equal(badPhone.status, 400);

  const weakPass = await reqJson('POST', '/api/auth/register', {
    name: 'Nguyen Van A',
    email: 'newuser@example.com',
    phone: '0901234567',
    password: '123'
  });
  assert.equal(weakPass.status, 400);

  // Attempt to register with role: ADMIN must still be forced to CUSTOMER
  const created = await reqJson('POST', '/api/auth/register', {
    name: 'Nguyen Thanh Vien 1',
    email: 'Nguyen1@Example.com',
    phone: '0901234567',
    password: 'matkhaumoi1',
    role: 'ADMIN'
  });
  assert.equal(created.status, 201);
  assert.equal(created.data.success, true);
  assert.equal(created.data.role, 'CUSTOMER');
  assert.equal(created.data.user.role, 'CUSTOMER');
  assert.equal(created.data.user.email, 'nguyen1@example.com');
  assert.equal(created.data.user.password, undefined);
  assert.equal(created.data.user.passwordHash, undefined);
  assert.ok(created.data.token);

  // Duplicate email must be rejected with 409 and must NOT overwrite existing user
  const dup = await reqJson('POST', '/api/auth/register', {
    name: 'Hacker',
    email: 'nguyen1@example.com',
    phone: '0999999999',
    password: 'hackedpassword'
  });
  assert.equal(dup.status, 409);

  // Registering with existing admin email must also be rejected with 409
  const dupAdmin = await reqJson('POST', '/api/auth/register', {
    name: 'Fake Admin',
    email: 'admin@fruit.vn',
    phone: '0911111111',
    password: 'password123'
  });
  assert.equal(dupAdmin.status, 409);

  // Original password must still work; hacker password must fail
  const loginOrig = await reqJson('POST', '/api/auth/login', {
    email: 'nguyen1@example.com',
    password: 'matkhaumoi1'
  });
  assert.equal(loginOrig.status, 200);

  const loginHack = await reqJson('POST', '/api/auth/login', {
    email: 'nguyen1@example.com',
    password: 'hackedpassword'
  });
  assert.equal(loginHack.status, 401);
});

test('5. Change Password: enforces auth, verifies current password, blocks targeting other accounts', async () => {
  // Unauthenticated request rejected
  const unauth = await reqJson('PUT', '/api/auth/password', {
    currentPassword: '123456',
    newPassword: 'newpassword99'
  });
  assert.equal(unauth.status, 401);

  // Login as nguyen1@example.com
  const login = await reqJson('POST', '/api/auth/login', {
    email: 'nguyen1@example.com',
    password: 'matkhaumoi1'
  });
  assert.equal(login.status, 200);
  const token = login.data.token;

  // Trying to change another user's password must fail with 403
  const otherUser = await reqJson(
    'PUT',
    '/api/auth/password',
    {
      email: 'buu@foodapp.vn',
      currentPassword: 'matkhaumoi1',
      newPassword: 'newpassword99'
    },
    token
  );
  assert.equal(otherUser.status, 403);

  // Wrong current password must fail with 401
  const wrongOld = await reqJson(
    'PUT',
    '/api/auth/password',
    {
      currentPassword: 'saimatkhaucu',
      newPassword: 'newpassword99'
    },
    token
  );
  assert.equal(wrongOld.status, 401);

  // Weak new password must fail with 400
  const weakNew = await reqJson(
    'PUT',
    '/api/auth/password',
    {
      currentPassword: 'matkhaumoi1',
      newPassword: '123'
    },
    token
  );
  assert.equal(weakNew.status, 400);

  // Valid password change succeeds and rotates token
  const changed = await reqJson(
    'PUT',
    '/api/auth/password',
    {
      currentPassword: 'matkhaumoi1',
      newPassword: 'newpassword99'
    },
    token
  );
  assert.equal(changed.status, 200);
  assert.equal(changed.data.success, true);
  assert.ok(changed.data.token && changed.data.token !== token);

  // Old password no longer works
  const oldLogin = await reqJson('POST', '/api/auth/login', {
    email: 'nguyen1@example.com',
    password: 'matkhaumoi1'
  });
  assert.equal(oldLogin.status, 401);

  // New password works
  const newLogin = await reqJson('POST', '/api/auth/login', {
    email: 'nguyen1@example.com',
    password: 'newpassword99'
  });
  assert.equal(newLogin.status, 200);

  // Other customer account (buu@foodapp.vn) is completely unaffected
  const buuLogin = await reqJson('POST', '/api/auth/login', {
    email: 'buu@foodapp.vn',
    password: '123456'
  });
  assert.equal(buuLogin.status, 200);
});

test('6. Logout revokes session token on server', async () => {
  const login = await reqJson('POST', '/api/auth/login', {
    email: 'buu@foodapp.vn',
    password: '123456'
  });
  const token = login.data.token;

  const meBefore = await reqJson('GET', '/api/auth/me', undefined, token);
  assert.equal(meBefore.status, 200);

  const logout = await reqJson('POST', '/api/auth/logout', {}, token);
  assert.equal(logout.status, 200);

  const meAfter = await reqJson('GET', '/api/auth/me', undefined, token);
  assert.equal(meAfter.status, 401);
});

test('7. Non-Auth APIs (fruits, orders, store, health) remain intact for Members 2, 3, 4', async () => {
  const health = await reqJson('GET', '/api/health');
  assert.equal(health.status, 200);

  const fruits = await reqJson('GET', '/api/fruits');
  assert.equal(fruits.status, 200);
  assert.ok(Array.isArray(fruits.data.data) && fruits.data.data.length >= 9);

  const orders = await reqJson('GET', '/api/orders');
  assert.equal(orders.status, 200);
  assert.ok(Array.isArray(orders.data.data));

  const store = await reqJson('GET', '/api/store');
  assert.equal(store.status, 200);
  assert.equal(store.data.data.name, 'Quán Trái Cây Cắt Sẵn FreshCut');
});
