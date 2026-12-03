const http = require('http');
const fs = require('fs');
const path = require('path');
const url = require('url');
const authService = require('./authService');

const { initializeApp } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');
const firebaseAuth = getAuth(initializeApp({ projectId: 'freshcut-478e5' }));

const PORT = Number(process.env.PORT) || 3000;
const DB_FILE = process.env.DB_FILE
  ? path.resolve(process.env.DB_FILE)
  : path.join(__dirname, 'db.json');

// Bộ nhớ lưu các giao dịch QR đang chờ Ngân hàng MB Bank / Admin xác nhận
const pendingPayments = Object.create(null);
// Giữ giao dịch đang có khi nạp phiên bản backend mới trên máy demo.
if (process.env.FRESHCUT_QR_HANDOFF) {
  for (const payment of JSON.parse(process.env.FRESHCUT_QR_HANDOFF)) {
    pendingPayments[payment.txCode] = payment;
  }
  delete process.env.FRESHCUT_QR_HANDOFF;
}
const sessionStore = authService.createSessionStore();

const DEFAULT_DB = {
  store: {
    name: "Quán Trái Cây Cắt Sẵn FreshCut",
    address: "123 Nguyễn Văn Cừ, Quận 5, TP.HCM",
    phone: "0352847621",
    deliveryFee: 15000,
    isOpen: true
  },
  users: [
    {
      name: "Admin Quản Trị",
      email: "admin@fruit.vn",
      phone: "0352847621",
      password: "admin123",
      role: "ADMIN"
    },
    {
      name: "Pham Ngoc Thanh Phong",
      email: "buu@foodapp.vn",
      phone: "0352847621",
      password: "123456",
      role: "CUSTOMER"
    }
  ],
  fruits: [
    {
      id: "fr1",
      name: "Hộp Xoài Cát Hòa Lộc Cắt Sẵn (400g)",
      category: "Hộp cắt sẵn",
      price: 45000,
      rating: "4.9",
      description: "Xoài chín tới dẻo thơm hoặc xoài keo giòn chua ngọt, gọt vỏ cắt miếng sẵn, tặng kèm hũ muối tôm Tây Ninh & mắm đường.",
      emoji: "🥭"
    },
    {
      id: "fr2",
      name: "Hộp Dưa Hấu Không Hạt Ướp Lạnh (450g)",
      category: "Hộp cắt sẵn",
      price: 35000,
      rating: "4.9",
      description: "Dưa hấu đỏ mọng ngọt lịm, không hạt, cắt miếng vuông vừa ăn, ướp lạnh mát sảng khoái kèm nĩa và muối ớt.",
      emoji: "🍉"
    },
    {
      id: "fr3",
      name: "Khay Trái Cây Nhiệt Đới Mix 5 Vị (600g)",
      category: "Mix thập cẩm",
      price: 75000,
      rating: "5.0",
      description: "Kết hợp 5 loại trái cây tươi: Xoài keo, Dưa hấu, Dứa mật, Ổi nữ hoàng và Thanh long đỏ, kèm 2 loại muối chấm.",
      emoji: "🍍"
    },
    {
      id: "fr4",
      name: "Hộp Dâu Tây Đà Lạt & Nho Xanh (350g)",
      category: "Mix thập cẩm",
      price: 69000,
      rating: "4.9",
      description: "Dâu tây Đà Lạt mọng đỏ chua ngọt dịu nhẹ kết hợp nho xanh không hạt giòn tan, rửa sạch bằng nước lọc RO.",
      emoji: "🍓"
    },
    {
      id: "fr5",
      name: "Hộp Kiwi Vàng & Táo Envy Cắt Sẵn (400g)",
      category: "Mix thập cẩm",
      price: 79000,
      rating: "4.8",
      description: "Kiwi vàng New Zealand giàu Vitamin C mix cùng táo Envy Mỹ giòn ngọt, gọt sẵn đóng hộp tiện lợi.",
      emoji: "🥝"
    },
    {
      id: "fr6",
      name: "Hộp Ổi Hồng & Mận An Phước Giòn Ngọt",
      category: "Hộp cắt sẵn",
      price: 35000,
      rating: "4.8",
      description: "Ổi hồng nữ hoàng bỏ ruột giòn rụm cùng mận An Phước ngọt thanh, tặng kèm muối ớt xanh chấm cực cuốn.",
      emoji: "🍑"
    },
    {
      id: "fr7",
      name: "Tô Trái Cây Dầm Sữa Chua Hy Lạp",
      category: "Trái cây dầm",
      price: 55000,
      rating: "4.9",
      description: "Bơ sáp, dâu tây, xoài chín, chuối và thanh long dầm cùng sữa chua Hy Lạp sánh mịn, rắc hạt granola & hạnh nhân.",
      emoji: "🥑"
    },
    {
      id: "fr8",
      name: "Trái Cây Tô Dầm Sữa Đặc Đá Tuyết",
      category: "Trái cây dầm",
      price: 45000,
      rating: "4.8",
      description: "Đầy ắp 7 loại trái cây tươi theo mùa dầm sữa đặc, cốt dừa béo ngậy và trân châu trắng giòn dai.",
      emoji: "🍧"
    },
    {
      id: "fr9",
      name: "Nước Ép Cam Tươi & Dứa Mật Nguyên Chất",
      category: "Nước ép tươi",
      price: 38000,
      rating: "4.9",
      description: "Ép lạnh 100% từ cam vàng tươi và dứa mật nguyên chất, không đường hóa học, giữ trọn dưỡng chất.",
      emoji: "🍊"
    }
  ],
  orders: [
    {
      orderId: "#FR-2041",
      dateTime: "17/11/2026 - 15:20",
      itemsSummary: "1x Khay Trái Cây Nhiệt Đới Mix 5 Vị (600g)\n1x Tô Trái Cây Dầm Sữa Chua Hy Lạp",
      totalPrice: 145000,
      address: "TP. Hồ Chí Minh",
      status: "Đã thanh toán (QR)"
    },
    {
      orderId: "#FR-2035",
      dateTime: "16/11/2026 - 10:05",
      itemsSummary: "1x Hộp Dâu Tây Đà Lạt & Nho Xanh (350g)\n1x Hộp Xoài Cát Hòa Lộc Cắt Sẵn (400g)",
      totalPrice: 129000,
      address: "TP. Hồ Chí Minh",
      status: "Hoàn thành"
    }
  ]
};

function loadDb() {
  if (!fs.existsSync(DB_FILE)) {
    const seeded = JSON.parse(JSON.stringify(DEFAULT_DB));
    authService.migrateLegacyUsers(seeded.users);
    fs.writeFileSync(DB_FILE, JSON.stringify(seeded, null, 2), 'utf8');
    return seeded;
  }
  try {
    const parsed = JSON.parse(fs.readFileSync(DB_FILE, 'utf8'));
    if (authService.migrateLegacyUsers(parsed.users)) {
      saveDb(parsed);
    }
    return parsed;
  } catch (e) {
    const fallback = JSON.parse(JSON.stringify(DEFAULT_DB));
    authService.migrateLegacyUsers(fallback.users);
    return fallback;
  }
}

function saveDb(data) {
  fs.writeFileSync(DB_FILE, JSON.stringify(data, null, 2), 'utf8');
}

function sendJson(res, statusCode, payload, req) {
  const headers = {
    'Content-Type': 'application/json; charset=utf-8',
    'Access-Control-Allow-Methods': 'GET, POST, PUT, DELETE, OPTIONS',
    'Access-Control-Allow-Headers': 'Content-Type, Authorization'
  };
  const pathname = req ? url.parse(req.url || '').pathname || '' : '';
  if (pathname.startsWith('/api/auth/')) {
    const origin = req && req.headers ? req.headers.origin : '';
    if (origin && /^https?:\/\/(localhost|127\.0\.0\.1|10\.0\.2\.2)(:\d+)?$/i.test(origin)) {
      headers['Access-Control-Allow-Origin'] = origin;
      headers['Vary'] = 'Origin';
    }
  } else {
    headers['Access-Control-Allow-Origin'] = '*';
  }
  res.writeHead(statusCode, headers);
  res.end(JSON.stringify(payload, null, 2));
}

function sendHtml(res, html) {
  res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
  res.end(html);
}

function parseBody(req) {
  return new Promise((resolve) => {
    let body = '';
    req.on('data', chunk => { body += chunk.toString(); });
    req.on('end', () => {
      try {
        resolve(body ? JSON.parse(body) : {});
      } catch (e) {
        resolve({});
      }
    });
  });
}

// Trang Web Quản Trị Admin + Cổng Xác Nhận VietQR MB Bank (http://localhost:3000/admin & /mbbank)
function renderAdminAndMbBankPortalHtml() {
  return `<!DOCTYPE html>
<html lang="vi">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>Admin FreshCut & Cổng Xác Nhận MB Bank VietQR</title>
  <style>
    * { box-sizing: border-box; }
    body { font-family: 'Segoe UI', Arial, sans-serif; background: #f1f8e9; margin: 0; padding: 20px; color: #1e293b; }
    .container { max-width: 820px; margin: 0 auto; }
    .header { background: linear-gradient(135deg, #1b5e20, #2e7d32); color: white; padding: 20px 24px; border-radius: 16px; box-shadow: 0 4px 14px rgba(27,94,32,0.22); }
    .header h1 { margin: 0 0 6px 0; font-size: 21px; }
    .header p { margin: 0; opacity: 0.92; font-size: 13.5px; }
    .account-box { background: white; border-radius: 14px; padding: 14px 18px; margin-top: 14px; display: flex; justify-content: space-between; align-items: center; border-left: 5px solid #2563eb; box-shadow: 0 2px 8px rgba(0,0,0,0.06); }
    .kpi-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; margin-top: 14px; }
    .kpi { background: white; border-radius: 14px; padding: 14px; text-align: center; box-shadow: 0 2px 8px rgba(0,0,0,0.06); border: 1px solid #c8e6c9; }
    .kpi-label { font-size: 12.5px; color: #33691e; font-weight: 600; }
    .kpi-val { font-size: 20px; font-weight: 800; color: #1b5e20; margin-top: 4px; }
    .kpi-val.orange { color: #e65100; }
    .tabs { display: flex; gap: 10px; margin-top: 16px; }
    .tab-btn { flex: 1; padding: 12px 16px; border: none; border-radius: 12px; font-size: 15px; font-weight: 700; cursor: pointer; background: #c8e6c9; color: #1b5e20; transition: 0.2s; }
    .tab-btn.active { background: #1b5e20; color: white; box-shadow: 0 3px 10px rgba(27,94,32,0.25); }
    .section-title { margin: 18px 0 10px 0; font-size: 15px; font-weight: 700; color: #1b5e20; }
    .card { background: white; border-radius: 14px; padding: 16px 18px; margin-bottom: 12px; box-shadow: 0 2px 10px rgba(0,0,0,0.06); border: 1.5px solid #c8e6c9; }
    .card.pending-card { border-color: #f59e0b; background: #fffbeb; }
    .card.paid-card { border-color: #22c55e; background: #f0fdf4; }
    .card-top { display: flex; justify-content: space-between; align-items: center; gap: 8px; margin-bottom: 6px; }
    .code { font-size: 17px; font-weight: 800; color: #1e3a8a; }
    .badge { padding: 4px 12px; border-radius: 20px; font-size: 12px; font-weight: 700; white-space: nowrap; }
    .badge.pending { background: #fef3c7; color: #b45309; }
    .badge.paid { background: #16a34a; color: white; }
    .badge.cancel { background: #dc2626; color: white; }
    .badge.shipping { background: #0284c7; color: white; }
    .amount { font-size: 20px; font-weight: 800; color: #e65100; margin: 6px 0; }
    .meta { font-size: 13.5px; color: #475569; line-height: 1.5; white-space: pre-line; }
    .btn-confirm { background: #16a34a; color: white; border: none; padding: 13px 18px; font-size: 15px; font-weight: 700; border-radius: 10px; cursor: pointer; width: 100%; margin-top: 10px; }
    .btn-confirm:hover { background: #15803d; }
    .actions { display: flex; gap: 8px; margin-top: 12px; flex-wrap: wrap; }
    .btn-sm { flex: 1; min-width: 100px; border: none; padding: 9px 10px; border-radius: 8px; color: white; font-weight: 700; font-size: 13px; cursor: pointer; }
    .btn-ship { background: #0288d1; }
    .btn-done { background: #2e7d32; }
    .btn-cancel { background: #d32f2f; }
    .btn-del { flex: 0 0 auto; min-width: 44px; background: #64748b; }
    .empty { background: white; border-radius: 14px; padding: 32px 18px; text-align: center; color: #64748b; border: 1.5px dashed #a5d6a7; line-height: 1.6; }
  </style>
</head>
<body>
  <div class="container">
    <div class="header">
      <h1>WEB ADMIN FRESHCUT & CỔNG XÁC NHẬN MB BANK VIETQR</h1>
      <p>Duyệt thanh toán QR & Quản lý đơn hàng trực tiếp theo thời gian thực</p>
    </div>

    <div class="account-box">
      <div>
        <div style="font-size:12.5px;color:#64748b;">Tài khoản nhận tiền VietQR</div>
        <div style="font-size:16.5px;font-weight:700;color:#0f172a;margin-top:2px;">PHAM NGOC THANH PHONG</div>
      </div>
      <div style="text-align:right;">
        <div style="font-size:12.5px;color:#64748b;">MB Bank (Napas 24/7)</div>
        <div style="font-size:17.5px;font-weight:800;color:#2563eb;margin-top:2px;">0352847621</div>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="kpi">
        <div class="kpi-label">QR Chờ Duyệt</div>
        <div class="kpi-val orange" id="kpiPending">0</div>
      </div>
      <div class="kpi">
        <div class="kpi-label">Tổng Đơn Hàng</div>
        <div class="kpi-val" id="kpiOrders">0</div>
      </div>
      <div class="kpi">
        <div class="kpi-label">Doanh Thu</div>
        <div class="kpi-val orange" id="kpiRevenue">0đ</div>
      </div>
    </div>

    <div class="tabs">
      <button id="tabQrBtn" class="tab-btn active" onclick="switchTab('qr')">Duyệt Thanh Toán QR (<span id="badgeQrCount">0</span>)</button>
      <button id="tabOrdersBtn" class="tab-btn" onclick="switchTab('orders')">Quản Lý Đơn Hàng (<span id="badgeOrderCount">0</span>)</button>
    </div>

    <div id="panelQr">
      <div class="section-title">GIAO DỊCH VIETQR TỪ APP ANDROID (Tự động cập nhật)</div>
      <div id="txList">Đang tải...</div>
    </div>

    <div id="panelOrders" style="display:none;">
      <div class="section-title">DANH SÁCH ĐƠN HÀNG ĐÃ ĐẶT (Đồng bộ 2 chiều với App Android)</div>
      <div id="orderList">Đang tải...</div>
    </div>
  </div>

  <script>
    let currentTab = 'qr';

    function formatVnd(n) {
      return Number(n || 0).toLocaleString('vi-VN') + 'đ';
    }

    function switchTab(tab) {
      currentTab = tab;
      document.getElementById('tabQrBtn').classList.toggle('active', tab === 'qr');
      document.getElementById('tabOrdersBtn').classList.toggle('active', tab === 'orders');
      document.getElementById('panelQr').style.display = tab === 'qr' ? 'block' : 'none';
      document.getElementById('panelOrders').style.display = tab === 'orders' ? 'block' : 'none';
    }

    async function loadAll() {
      try {
        const [payRes, ordRes] = await Promise.all([
          fetch('/api/payments'),
          fetch('/api/orders')
        ]);
        const payJson = await payRes.json();
        const ordJson = await ordRes.json();

        const payments = payJson.data || [];
        const orders = ordJson.data || [];

        const pendingCount = payments.filter(p => p.status === 'PENDING').length;
        const revenue = orders
          .filter(o => !(o.status || '').includes('Đã hủy'))
          .reduce((sum, o) => sum + Number(o.totalPrice || 0), 0);

        document.getElementById('kpiPending').textContent = pendingCount + ' GD';
        document.getElementById('kpiOrders').textContent = orders.length + ' đơn';
        document.getElementById('kpiRevenue').textContent = formatVnd(revenue);
        document.getElementById('badgeQrCount').textContent = pendingCount;
        document.getElementById('badgeOrderCount').textContent = orders.length;

        renderPayments(payments);
        renderOrders(orders);
      } catch (e) {}
    }

    function renderPayments(list) {
      const container = document.getElementById('txList');
      if (list.length === 0) {
        container.innerHTML = '<div class="empty">Hiện chưa có khách nào mở mã QR thanh toán.<br>Hãy bấm <b>"Hiện Mã QR Để Thanh Toán"</b> trên App Android, giao dịch sẽ tự động hiện lên tại đây.</div>';
        return;
      }

      container.innerHTML = list.map(tx => {
        const isPaid = tx.status === 'PAID';
        return \`
          <div class="card \${isPaid ? 'paid-card' : 'pending-card'}">
            <div class="card-top">
              <span class="code">Nội dung CK: \${tx.txCode}</span>
              <span class="badge \${isPaid ? 'paid' : 'pending'}">\${isPaid ? 'ĐÃ DUYỆT & BÁO VỀ APP' : 'Đang chờ xác nhận...'}</span>
            </div>
            <div class="amount">+\${formatVnd(tx.amount)}</div>
            <div class="meta">Khách hàng: <b>\${tx.customerName || 'Khách mua hàng'}</b>\${tx.itemsSummary ? '\\nMón đặt:\\n' + tx.itemsSummary : ''}\\nThời gian: \${tx.createdAt}</div>
            \${!isPaid ? \`
              <button class="btn-confirm" onclick="confirmPayment('\${tx.txCode}')">
                XÁC NHẬN ĐÃ NHẬN TIỀN QR (+\${formatVnd(tx.amount)})
              </button>
            \` : '<div style="margin-top:8px;color:#15803d;font-weight:700;font-size:14px;">Màn hình máy ảo Android đã tự động báo Thanh toán thành công.</div>'}
          </div>
        \`;
      }).join('');
    }

    function renderOrders(orders) {
      const container = document.getElementById('orderList');
      if (orders.length === 0) {
        container.innerHTML = '<div class="empty">Chưa có đơn hàng nào.</div>';
        return;
      }

      container.innerHTML = orders.map(o => {
        let badgeCls = 'paid';
        if ((o.status || '').includes('hủy')) badgeCls = 'cancel';
        else if ((o.status || '').includes('giao')) badgeCls = 'shipping';
        const encId = encodeURIComponent(o.orderId);
        return \`
          <div class="card">
            <div class="card-top">
              <span class="code" style="color:#1b5e20;">Đơn \${o.orderId}</span>
              <span class="badge \${badgeCls}">\${o.status}</span>
            </div>
            <div class="meta">Thời gian: \${o.dateTime}  |  Địa chỉ: \${o.address}\\n\${o.itemsSummary}</div>
            <div class="amount" style="font-size:17px;">Tổng thu: \${formatVnd(o.totalPrice)}</div>
            <div class="actions">
              <button class="btn-sm btn-ship" onclick="updateOrder('\${encId}', 'Đang giao lạnh')">Giao lạnh</button>
              <button class="btn-sm btn-done" onclick="updateOrder('\${encId}', 'Đã thanh toán & Hoàn thành')">Hoàn thành</button>
              <button class="btn-sm btn-cancel" onclick="updateOrder('\${encId}', 'Đã hủy')">Hủy đơn</button>
              <button class="btn-sm btn-del" onclick="deleteOrder('\${encId}')">Xóa</button>
            </div>
          </div>
        \`;
      }).join('');
    }

    async function confirmPayment(txCode) {
      await fetch('/api/payments/' + encodeURIComponent(txCode) + '/confirm', { method: 'POST' });
      loadAll();
    }

    async function updateOrder(encId, status) {
      await fetch('/api/orders/' + encId + '/status', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ status })
      });
      loadAll();
    }

    async function deleteOrder(encId) {
      if (!confirm('Xóa đơn hàng này?')) return;
      await fetch('/api/orders/' + encId, { method: 'DELETE' });
      loadAll();
    }

    loadAll();
    setInterval(loadAll, 1500);
  </script>
</body>
</html>`;
}

const server = http.createServer(async (req, res) => {
  const parsedUrl = url.parse(req.url, true);
  const pathname = parsedUrl.pathname;
  const method = req.method;

  if (method === 'OPTIONS') {
    return sendJson(res, 200, { status: 'ok' }, req);
  }

  // Giao diện Web Admin + Cổng Ngân Hàng MB Bank: http://localhost:3000/admin hoặc /mbbank
  if (method === 'GET' && (pathname === '/mbbank' || pathname === '/admin' || pathname === '/')) {
    return sendHtml(res, renderAdminAndMbBankPortalHtml());
  }

  // API Quản lý Giao dịch Thanh toán QR thời gian thực
  if (method === 'GET' && pathname === '/api/payments') {
    const list = Object.values(pendingPayments).reverse();
    return sendJson(res, 200, { success: true, data: list });
  }

  if (method === 'POST' && pathname === '/api/payments/create') {
    const body = await parseBody(req);
    const txCode = body.txCode || ('FC' + Math.floor(1000 + Math.random() * 8999));
    const tx = {
      txCode,
      amount: Number(body.amount) || 0,
      customerName: body.customerName || 'Khách mua hàng',
      itemsSummary: body.itemsSummary || '',
      status: 'PENDING',
      createdAt: new Date().toLocaleTimeString('vi-VN') + ' - ' + new Date().toLocaleDateString('vi-VN')
    };
    pendingPayments[txCode] = tx;
    console.log(`[MB-BANK QR] Khởi tạo chờ thanh toán: ${txCode} - ${tx.amount}đ (${tx.customerName})`);
    return sendJson(res, 201, { success: true, data: tx });
  }

  if (pathname.startsWith('/api/payments/')) {
    const parts = pathname.replace('/api/payments/', '').split('/');
    const txCode = decodeURIComponent(parts[0]);
    const action = parts[1];

    if (method === 'GET' && !action) {
      const tx = pendingPayments[txCode];
      if (!tx) return sendJson(res, 404, { success: false, status: 'NOT_FOUND' });
      return sendJson(res, 200, { success: true, status: tx.status, data: tx });
    }

    if ((method === 'POST' || method === 'PUT') && action === 'confirm') {
      if (!pendingPayments[txCode]) {
        pendingPayments[txCode] = {
          txCode,
          amount: 0,
          customerName: 'Khách mua hàng',
          itemsSummary: '',
          status: 'PAID',
          createdAt: new Date().toLocaleTimeString('vi-VN')
        };
      } else {
        pendingPayments[txCode].status = 'PAID';
      }
      console.log(`[MB-BANK QR] ✅ ĐÃ XÁC NHẬN NHẬN TIỀN GIAO DỊCH: ${txCode}`);
      return sendJson(res, 200, { success: true, status: 'PAID', data: pendingPayments[txCode] });
    }
  }

  const db = loadDb();

  if (method === 'GET' && (pathname === '/api/health' || pathname === '/api')) {
    return sendJson(res, 200, {
      success: true,
      message: "FreshCut Fruit REST API + Web Admin + MB Bank VietQR đang hoạt động!",
      adminPortal: "http://localhost:3000/admin",
      mbbankPortal: "http://localhost:3000/mbbank"
    });
  }

  if (method === 'POST' && pathname === '/api/auth/login') {
    const body = await parseBody(req);
    const rawEmail = typeof body.email === 'string' ? body.email.trim() : '';
    const rawPassword = typeof body.password === 'string' ? body.password : '';

    const emailErr = authService.validateEmail(rawEmail, true);
    if (emailErr) {
      return sendJson(res, 400, { success: false, message: emailErr }, req);
    }
    if (!rawPassword) {
      return sendJson(res, 400, { success: false, message: 'Vui lòng nhập mật khẩu' }, req);
    }

    const lookupEmail =
      authService.normalizeEmail(rawEmail) === 'admin'
        ? 'admin@fruit.vn'
        : authService.normalizeEmail(rawEmail);

    const user = db.users.find((u) => authService.normalizeEmail(u.email) === lookupEmail);
    const check = authService.verifyPassword(rawPassword, user);
    if (!user || !check.valid) {
      return sendJson(
        res,
        401,
        { success: false, message: 'Email hoặc mật khẩu không chính xác!' },
        req
      );
    }

    if (check.needsMigration) {
      user.passwordHash = authService.hashPassword(rawPassword);
      delete user.password;
      saveDb(db);
    }

    const session = sessionStore.issueToken(user);
    const safeUser = authService.sanitizeUser(user);
    return sendJson(
      res,
      200,
      {
        success: true,
        token: session.token,
        expiresAt: session.expiresAt,
        role: safeUser.role,
        name: safeUser.name,
        email: safeUser.email,
        user: safeUser
      },
      req
    );
  }

  if (method === 'POST' && pathname === '/api/auth/register') {
    return sendJson(res, 410, { success: false, message: 'Cập nhật app để đăng ký qua Firebase.' }, req);
  }

  if (method === 'POST' && pathname === '/api/auth/provider') {
    const body = await parseBody(req);
    const email = authService.normalizeEmail(body.email);
    const legacy = loadDb().users.some(u => !u.firebaseUid && authService.normalizeEmail(u.email) === email);
    return sendJson(res, 200, { success: true, provider: legacy ? 'legacy' : 'firebase' }, req);
  }

  if (method === 'POST' && pathname === '/api/auth/firebase') {
    const body = await parseBody(req);
    const match = /^Bearer (\S+)$/i.exec(req.headers.authorization || '');
    let identity;
    try {
      if (match) identity = await firebaseAuth.verifyIdToken(match[1]);
    } catch {
      return sendJson(res, 401, { success: false, message: 'Phiên Firebase không hợp lệ.' }, req);
    }
    if (!identity || !identity.email || identity.firebase.sign_in_provider !== 'password') {
      return sendJson(res, 401, { success: false, message: 'Hãy đăng nhập bằng email và mật khẩu.' }, req);
    }
    const store = loadDb();
    const email = authService.normalizeEmail(identity.email);
    let user = store.users.find(u => authService.normalizeEmail(u.email) === email);
    if (user && user.firebaseUid !== identity.uid) {
      return sendJson(res, 409, { success: false, message: 'Email này thuộc tài khoản đã có.' }, req);
    }
    if (!user) {
      user = { firebaseUid: identity.uid, email, name: identity.name || email,
        phone: typeof body.phone === 'string' ? body.phone : '', role: 'CUSTOMER' };
      store.users.push(user);
      saveDb(store);
    }
    if (body.renewSessions === true) sessionStore.revokeAllForEmail(email, null);
    const session = sessionStore.issueToken(user);
    return sendJson(res, 200, { success: true, role: user.role, token: session.token,
      expiresAt: session.expiresAt, user: authService.sanitizeUser(user) }, req);
  }

  if (method === 'GET' && pathname === '/api/auth/me') {
    const auth = sessionStore.verifyAuthHeader(req.headers.authorization, db.users);
    if (!auth.ok) {
      return sendJson(res, auth.status, { success: false, message: auth.message }, req);
    }
    const safeUser = authService.sanitizeUser(auth.user);
    return sendJson(
      res,
      200,
      {
        success: true,
        role: safeUser.role,
        expiresAt: auth.expiresAt,
        user: safeUser
      },
      req
    );
  }

  if (method === 'POST' && pathname === '/api/auth/logout') {
    sessionStore.revokeAuthHeader(req.headers.authorization);
    return sendJson(res, 200, { success: true, message: 'Đã đăng xuất thành công' }, req);
  }

  if (method === 'PUT' && pathname === '/api/auth/password') {
    const auth = sessionStore.verifyAuthHeader(req.headers.authorization, db.users);
    if (!auth.ok) {
      return sendJson(res, auth.status, { success: false, message: auth.message }, req);
    }

    const body = await parseBody(req);
    const requestedEmail = typeof body.email === 'string' ? body.email.trim() : '';
    if (requestedEmail && authService.normalizeEmail(requestedEmail) !== auth.email) {
      return sendJson(
        res,
        403,
        { success: false, message: 'Bạn chỉ được phép đổi mật khẩu của tài khoản đang đăng nhập!' },
        req
      );
    }

    const currentPassword =
      typeof body.currentPassword === 'string'
        ? body.currentPassword
        : typeof body.oldPassword === 'string'
          ? body.oldPassword
          : '';
    const newPassword = typeof body.newPassword === 'string' ? body.newPassword : '';

    if (!currentPassword) {
      return sendJson(
        res,
        400,
        { success: false, message: 'Vui lòng nhập mật khẩu hiện tại' },
        req
      );
    }

    const newPassErr = authService.validatePassword(newPassword, 'Mật khẩu mới');
    if (newPassErr) {
      return sendJson(res, 400, { success: false, message: newPassErr }, req);
    }

    const verifyOld = authService.verifyPassword(currentPassword, auth.user);
    if (!verifyOld.valid) {
      return sendJson(
        res,
        401,
        { success: false, message: 'Mật khẩu hiện tại không chính xác!' },
        req
      );
    }

    if (currentPassword === newPassword) {
      return sendJson(
        res,
        400,
        { success: false, message: 'Mật khẩu mới phải khác mật khẩu hiện tại!' },
        req
      );
    }

    auth.user.passwordHash = authService.hashPassword(newPassword);
    delete auth.user.password;
    saveDb(db);

    // Vô hiệu hóa các phiên đăng nhập cũ và cấp token mới cho phiên hiện tại
    sessionStore.revokeAllForEmail(auth.email, null);
    const refreshedSession = sessionStore.issueToken(auth.user);
    return sendJson(
      res,
      200,
      {
        success: true,
        message: 'Đã cập nhật mật khẩu thành công!',
        token: refreshedSession.token,
        expiresAt: refreshedSession.expiresAt
      },
      req
    );
  }

  if (method === 'GET' && pathname === '/api/fruits') {
    return sendJson(res, 200, { success: true, count: db.fruits.length, data: db.fruits });
  }

  if (method === 'POST' && pathname === '/api/fruits') {
    const body = await parseBody(req);
    // Read after receiving the body so concurrent product submissions see the latest catalog.
    const catalog = loadDb();
    const existing = catalog.fruits.find(fruit => fruit.id === body.id);
    if (existing) return sendJson(res, 200, { success: true, data: existing });
    const newFruit = {
      id: body.id || ('custom_' + Date.now()),
      name: body.name || 'Hộp trái cây mới',
      category: body.category || 'Hộp cắt sẵn',
      price: Number(body.price) || 45000,
      rating: body.rating || '5.0',
      description: body.description || 'Trái cây tươi cắt sẵn trong ngày.',
      emoji: body.emoji || '🍇',
      imageUrl: typeof body.imageUrl === 'string' && body.imageUrl.startsWith('https://') ? body.imageUrl : ''
    };
    catalog.fruits.unshift(newFruit);
    saveDb(catalog);
    return sendJson(res, 201, { success: true, data: newFruit });
  }

  const ratingRoute = pathname.match(/^\/api\/fruits\/([^/]+)\/rating$/);
  if (ratingRoute && (method === 'GET' || method === 'PUT')) {
    const body = method === 'PUT' ? await parseBody(req) : null;
    const store = loadDb();
    const auth = sessionStore.verifyAuthHeader(req.headers.authorization, store.users);
    if (!auth.ok) return sendJson(res, auth.status, { success: false, message: auth.message }, req);
    const fruit = store.fruits.find(item => item.id === decodeURIComponent(ratingRoute[1]));
    if (!fruit) return sendJson(res, 404, { success: false });
    const reviews = store.productRatings || [];
    const mine = reviews.filter(row => row.fruitId === fruit.id && row.email === auth.email);
    const used = new Set(mine.map(row => row.orderKey));
    const purchases = store.orders.filter(order => {
      if (order.buyerEmail !== auth.email ||
          !['Hoàn thành', 'Đã thanh toán & Hoàn thành'].includes(order.status)) return false;
      if (Array.isArray(order.productIds)) return order.productIds.includes(fruit.id);
      // Đơn cũ chỉ lưu tên món. Chỉ ghép khi tên xác định đúng một sản phẩm.
      const uniqueName = store.fruits.filter(item => item.name === fruit.name).length === 1;
      return uniqueName && String(order.itemsSummary || '').split(/\r?\n/)
        .some(line => line.replace(/^\s*\d+\s*x\s*/i, '').trim() === fruit.name);
    }).reverse();
    const available = purchases.map(order => order.reviewKey || order.orderId).filter(key => !used.has(key));
    // Lượt đánh giá từ phiên bản cũ cũng chiếm một lần mua.
    const remaining = available.slice(mine.filter(row => !row.orderKey).length);
    if (method === 'GET') {
      return sendJson(res, 200, { success: true, canRate: remaining.length > 0,
        orderKey: remaining[0] || null, remaining: remaining.length, alreadyRated: mine.length > 0 });
    }
    if (!body.orderKey || !remaining.includes(body.orderKey)) {
      return sendJson(res, 403, { success: false, message: 'Đơn này không còn lượt đánh giá cho sản phẩm' });
    }
    if (!Number.isInteger(body.stars) || body.stars < 1 || body.stars > 5) {
      return sendJson(res, 400, { success: false, message: 'Chọn từ 1 đến 5 sao' });
    }
    reviews.push({ fruitId: fruit.id, email: auth.email, orderKey: body.orderKey, stars: body.stars });
    store.productRatings = reviews;
    const votes = reviews.filter(row => row.fruitId === fruit.id);
    fruit.rating = (votes.reduce((sum, row) => sum + row.stars, 0) / votes.length).toFixed(1);
    saveDb(store);
    return sendJson(res, 200, { success: true, rating: fruit.rating });
  }

  if (pathname.startsWith('/api/fruits/')) {
    const id = decodeURIComponent(pathname.replace('/api/fruits/', ''));
    if (method === 'PUT') {
      const body = await parseBody(req);
      const item = db.fruits.find(f => f.id === id);
      if (!item) return sendJson(res, 404, { success: false, message: 'Không tìm thấy sản phẩm' });
      if (body.imageUrl !== undefined) {
        if (typeof body.imageUrl !== 'string' || !body.imageUrl.startsWith('https://')) {
          return sendJson(res, 400, { success: false, message: 'URL ảnh không hợp lệ' });
        }
        item.imageUrl = body.imageUrl;
      }
      if (body.name) item.name = body.name;
      if (body.category) item.category = body.category;
      if (body.price !== undefined) item.price = Number(body.price);
      if (body.description !== undefined) item.description = body.description;
      if (body.emoji) item.emoji = body.emoji;
      saveDb(db);
      return sendJson(res, 200, { success: true, data: item });
    }
    if (method === 'DELETE') {
      db.fruits = db.fruits.filter(f => f.id !== id);
      saveDb(db);
      return sendJson(res, 200, { success: true, message: 'Đã xóa sản phẩm ' + id });
    }
  }

  if (method === 'GET' && pathname === '/api/orders') {
    return sendJson(res, 200, { success: true, count: db.orders.length, data: db.orders });
  }

  if (method === 'POST' && pathname === '/api/orders') {
    const body = await parseBody(req);
    const store = loadDb();
    const buyer = sessionStore.verifyAuthHeader(req.headers.authorization, store.users);
    const ids = Array.isArray(body.productIds) ? body.productIds : [];
    const newOrder = {
      orderId: body.orderId || ('#FR-' + Math.floor(2000 + Math.random() * 7900)),
      dateTime: body.dateTime || new Date().toLocaleString('vi-VN'),
      itemsSummary: body.itemsSummary || '',
      totalPrice: Number(body.totalPrice) || 0,
      address: body.address || 'TP. Hồ Chí Minh',
      status: body.status || 'Đã thanh toán (QR)'
    };
    if (buyer.ok) {
      newOrder.reviewKey = require('crypto').randomUUID();
      newOrder.buyerEmail = buyer.email;
      newOrder.productIds = [...new Set(ids.filter(id => store.fruits.some(fruit => fruit.id === id)))];
      // Checkout creates a new order. Completion comes from the order-management flow.
      if (['Hoàn thành', 'Đã thanh toán & Hoàn thành'].includes(newOrder.status)) {
        newOrder.status = 'Chờ xử lý';
      }
    }
    store.orders.unshift(newOrder);
    saveDb(store);
    return sendJson(res, 201, { success: true, data: newOrder });
  }

  if (pathname.startsWith('/api/orders/')) {
    const parts = pathname.replace('/api/orders/', '').split('/');
    const orderId = decodeURIComponent(parts[0]);
    if (method === 'PUT') {
      const body = await parseBody(req);
      const ord = db.orders.find(o => o.orderId === orderId);
      if (!ord) return sendJson(res, 404, { success: false, message: 'Không tìm thấy đơn hàng' });
      if (body.status) ord.status = body.status;
      saveDb(db);
      return sendJson(res, 200, { success: true, data: ord });
    }
    if (method === 'DELETE') {
      db.orders = db.orders.filter(o => o.orderId !== orderId);
      saveDb(db);
      return sendJson(res, 200, { success: true, message: 'Đã xóa đơn hàng ' + orderId });
    }
  }

  if (pathname === '/api/store') {
    if (method === 'GET') {
      return sendJson(res, 200, { success: true, data: db.store });
    }
    if (method === 'PUT') {
      const body = await parseBody(req);
      db.store = {
        name: body.name || db.store.name,
        address: body.address || db.store.address,
        phone: body.phone || db.store.phone,
        deliveryFee: body.deliveryFee !== undefined ? Number(body.deliveryFee) : db.store.deliveryFee,
        isOpen: body.isOpen !== undefined ? Boolean(body.isOpen) : db.store.isOpen
      };
      saveDb(db);
      return sendJson(res, 200, { success: true, data: db.store });
    }
  }

  return sendJson(res, 404, { success: false, message: 'Endpoint không tồn tại: ' + pathname });
});

if (require.main === module) {
  loadDb();
  server.listen(PORT, '0.0.0.0', () => {
    console.log('====================================================');
    console.log(`  FRESHCUT REST API + WEB ADMIN RUNNING ON PORT ${PORT}`);
    console.log(`  Web Admin & MB Bank QR: http://localhost:${PORT}/admin`);
    console.log(`  Android Emulator URL:   http://10.0.2.2:${PORT}/api`);
    console.log('====================================================');
  });
}

module.exports = { server, loadDb, saveDb };
