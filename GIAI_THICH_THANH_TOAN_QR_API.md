
# TÀI LIỆU GIẢI THÍCH & VẤN ĐÁP PHẦN THANH TOÁN VIETQR QUA REST API
Dự án: **Ứng Dụng Quán Trái Cây Cắt Sẵn (Android Java + Node.js REST API)**

---

## 1. VỊ TRÍ CODE THANH TOÁN QR TRONG PROJECT

Toàn bộ luồng thanh toán QR gồm **4 file chính**:

1. **Giao diện & Luồng chờ xác nhận QR phía App Khách hàng:**
   * File: `app/src/main/java/com/example/foodappproject/cart_activity.java`
   * Hàm mở QR & Polling kiểm tra trạng thái: `showQrPaymentWaitingBankDialog()` *(dòng 165–301)*
   * Hàm xử lý khi ngân hàng báo thành công: `onBankConfirmedSuccess()` *(dòng 303–323)*
   * Ảnh mã QR: `app/src/main/res/drawable/qr_payment.png`

2. **Lớp gọi HTTP REST API từ Android lên Server:**
   * File: `app/src/main/java/com/example/foodappproject/ApiClient.java`
   * Dùng `HttpURLConnection` kết nối tới `http://10.0.2.2:3000/api` chạy trên `ExecutorService` (luồng nền) để tránh treo giao diện.

3. **Backend REST API & Cổng Xác Nhận Ngân Hàng / Web Admin:**
   * File: `backend-api/server.js`
   * Các API thanh toán QR: `/api/payments`, `/api/payments/create`, `/api/payments/:txCode`, `/api/payments/:txCode/confirm` *(dòng 424–470)*.
   * Giao diện Web Admin & Duyệt QR: `http://localhost:3000/admin` *(trên máy tính hoặc điện thoại ảo)* hoặc `http://192.168.1.2:3000/admin` *(trên điện thoại thật cùng Wi-Fi)*.

4. **Lưu đơn hàng & đồng bộ dữ liệu:**
   * File: `app/src/main/java/com/example/foodappproject/FoodDataManager.java`
   * Hàm `placeOrder()` tạo đơn hàng mới, xóa giỏ hàng và gửi `POST /api/orders` lên Server để lưu vào `backend-api/db.json`.

---

## 2. LUỒNG HOẠT ĐỘNG 4 BƯỚC & DỮ LIỆU GỬI QUA API

```text
[App Khách Hàng]  ---1. POST /api/payments/create (PENDING)--->  [Node.js API Server]
[App Khách Hàng]  ---2. GET  /api/payments/FCxxxx (mỗi 1.5s)-->  [Node.js API Server]
[Web/App Admin ]  ---3. POST /api/payments/FCxxxx/confirm ---->  [Đổi PENDING -> PAID]
[App Khách Hàng]  <--4. Nhận status: "PAID" ------------------>  [Tạo đơn POST /api/orders]
```

### Bước 1: Khách bấm "Hiện Mã QR Để Thanh Toán" -> App gọi `POST /api/payments/create`
* Trong `cart_activity.java` (dòng `166–185`):
  * App tự sinh **mã giao dịch ngẫu nhiên** `txCode` (ví dụ `FC8056`) và tính tổng số tiền `totalAmount` (tiền trái cây + phí giao lạnh).
  * App gửi **HTTP POST** tới `/api/payments/create` kèm gói dữ liệu JSON:
    ```json
    {
      "txCode": "FC8056",
      "amount": 135000,
      "customerName": "Pham Ngoc Thanh Phong",
      "itemsSummary": "1x Hộp Xoài Cát Hòa Lộc\n1x Khay Trái Cây Mix 5 Vị"
    }
    ```
  * Backend `server.js` (dòng `429–443`) lưu giao dịch vào `pendingPayments[txCode]` với trạng thái khởi tạo **`"PENDING"`** (đang chờ thanh toán).
  * Màn hình App hiện ảnh VietQR, nội dung chuyển khoản `FC8056` và vòng xoay chờ (`ProgressBar`). **Khách hàng không có nút tự bấm "Đã thanh toán"** để chống gian lận.

### Bước 2: App dùng kỹ thuật Polling kiểm tra trạng thái mỗi 1.5 giây (`GET /api/payments/:txCode`)
* Trong `cart_activity.java` (dòng `276–300`):
  * App dùng `Handler` + `Runnable` (`pollHandler.postDelayed(..., 1500)`) kết hợp luồng nền (`new Thread`) gửi **HTTP GET** tới `/api/payments/FC8056`.
  * Server `server.js` (dòng `450–454`) trả về:
    ```json
    { "success": true, "status": "PENDING" }
    ```
  * Khi `status` vẫn là `"PENDING"`, vòng xoay tiếp tục quay và App sẽ hỏi lại sau mỗi `1.5` giây.

### Bước 3: Ngân hàng / Admin xác nhận đã nhận tiền -> Gọi `POST /api/payments/:txCode/confirm`
* Khi tiền đã vào tài khoản MB Bank (`0352847621`), người quản trị mở Web Admin (`http://localhost:3000/admin`) hoặc App Admin (`admin_activity.java`) bấm nút **`XÁC NHẬN ĐÃ NHẬN TIỀN QR`**.
* Hệ thống gửi **HTTP POST** tới `/api/payments/FC8056/confirm`.
* Server `server.js` (dòng `456–470`) cập nhật trạng thái của mã `FC8056` từ **`"PENDING"`** sang **`"PAID"`**.

### Bước 4: App Android nhận trạng thái `"PAID"` -> Tự động đóng QR & Hoàn tất đơn hàng
* Ở chu kỳ Polling tiếp theo (tối đa `1.5` giây sau), `GET /api/payments/FC8056` trả về:
  ```json
  { "success": true, "status": "PAID" }
  ```
* Trong `cart_activity.java` (dòng `285–322`):
  1. Dừng vòng lặp Polling (`stopPollingPayment()`) và dùng `runOnUiThread()` để đóng hộp thoại QR (`qrDialog.dismiss()`).
  2. Gọi `onBankConfirmedSuccess()` -> gọi `FoodDataManager.placeOrder()` để:
     * Xóa giỏ hàng hiện tại.
     * Lưu đơn hàng mới với trạng thái **`"Đã thanh toán QR (FC8056)"`**.
     * Gửi **`POST /api/orders`** lưu đơn hàng vĩnh viễn vào `backend-api/db.json`.
  3. Tự động chuyển giao diện sang tab **`Đã thanh toán`** (`switchTab(true)`) và hiện hộp thoại **`Thanh Toán Thành Công`**.

---

## 3. KỊCH BẢN DEMO TRƯỚC GIẢNG VIÊN

1. Mở sẵn **Máy ảo Android** (đăng nhập tài khoản khách) đặt cạnh trình duyệt web **`http://localhost:3000/admin`** (hoặc mở Chrome ngay trên máy ảo ở `http://localhost:3000/admin`).
2. Trên App Khách: Chọn hộp trái cây -> Vào Giỏ hàng -> Chọn thanh toán QR -> Bấm **Hiện Mã QR Để Thanh Toán**.
3. Chỉ cho thầy thấy giao dịch `FCxxxx` tự động xuất hiện bên Web Admin ở trạng thái **Đang chờ xác nhận**, còn bên App Khách không có nút tự xác nhận.
4. Bấm nút **XÁC NHẬN ĐÃ NHẬN TIỀN QR** trên Web Admin -> Chỉ sang máy ảo: không ai chạm vào điện thoại nhưng máy ảo tự động báo **Thanh Toán Thành Công** và chuyển sang mục **Đã thanh toán**.
5. Chuyển sang tab **Quản Lý Đơn Hàng** trên Web Admin (hoặc đăng nhập App Admin `admin@fruit.vn` / `admin123`) bấm **Giao lạnh / Hoàn thành** -> Quay lại App Khách thấy trạng thái đơn cũng tự động cập nhật đồng bộ.

---

## 4. CÂU HỎI VẤN ĐÁP THẦY HAY HỎI & CÁCH TRẢ LỜI

**Câu 1: Tại sao gọi API trong Android không gọi trực tiếp trên giao diện mà phải dùng `Thread` / `ExecutorService` và `runOnUiThread`?**
> **Trả lời:** Android không cho phép thực hiện các thao tác mạng trên Main Thread (UI Thread), nếu gọi trực tiếp sẽ bị lỗi `NetworkOnMainThreadException` hoặc gây đơ màn hình. Vì vậy em chạy `HttpURLConnection` trên luồng nền (`Thread` / `ExecutorService`), khi nhận được JSON `"PAID"` mới chuyển về `runOnUiThread()` để đóng hộp thoại QR và cập nhật giao diện an toàn.

**Câu 2: Nếu khách bấm "Hủy giao dịch" hoặc tắt màn hình thì luồng Polling có chạy mãi gây rò rỉ bộ nhớ (memory leak) không?**
> **Trả lời:** Không ạ. Em đã viết hàm `stopPollingPayment()` gọi `pollHandler.removeCallbacks(pollRunnable)` và đặt `isPollingPayment = false` tại cả 3 chỗ: khi bấm nút **Hủy giao dịch**, trong `setOnDismissListener()` của Dialog, và trong vòng đời `onDestroy()` của `cart_activity.java`.

**Câu 3: Tại sao trên máy ảo Android lại gọi API qua địa chỉ `10.0.2.2:3000` thay vì `localhost:3000`?**
> **Trả lời:** Vì bên trong máy ảo Android, `localhost` (`127.0.0.1`) trỏ về chính hệ điều hành của điện thoại ảo chứ không phải máy tính chạy Server. Địa chỉ `10.0.2.2` là cổng định tuyến (loopback alias) đặc biệt của Android Emulator để trỏ ra `localhost` của máy tính host. Ngoài ra em cũng cấu hình `adb reverse tcp:3000 tcp:3000` trong `run_app.bat` để trình duyệt trên máy ảo có thể vào trực tiếp bằng `localhost:3000`.

**Câu 4: Nếu đem hệ thống này chạy thực tế với ngân hàng thật thì phải sửa những gì?**
> **Trả lời:** Phía App Android **giữ nguyên 100% không cần sửa**. Phía Backend `server.js` chỉ cần gắn Webhook từ dịch vụ đọc biến động số dư ngân hàng (như SePay, Casso hoặc PayOS) trỏ thẳng vào endpoint `POST /api/payments/:txCode/confirm` để khi tiền vào tài khoản MB Bank thì tự động đổi trạng thái sang `"PAID"`.
