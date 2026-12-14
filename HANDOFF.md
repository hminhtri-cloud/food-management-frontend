# Bàn giao Bếp Nhà

> **14/12/2026 — bản mới 1.3.1:** xem đầu `REPORT.md` để có trạng thái hiện hành.
> APK cài thử: `../food-delivery-navigation-20261214/BepNha-1.3.1-public-debug.apk`.
> Đã test local/emulator; Web/backend đã lên release `user-web-20261214-4`.
> Public browser pass; helper smoke APK public chưa hoàn tất, xem `REPORT.md`.
> Các mục AWS/Git/APK cũ bên dưới là lịch sử, không phải trạng thái hiện tại.

## Bản cài

- Cài `app/build/outputs/apk/debug/app-debug.apk`.
- Package: `vn.foodmanagement.app.debug`, không thay ứng dụng release cũ.
- API người dùng: `https://api.hminhtri.cloud/`.
- API quản trị: `https://admin-api.hminhtri.cloud/`.
- SHA-256: `e72d6c30fcd3da0d9c0048a10188bdd2a1dfa31ee4af5edb60a173a15456e926`.
- Không có tài khoản/mật khẩu mặc định. Chọn đúng cổng khi đăng nhập.

## Đã kiểm chứng

- Backend: 81/81 bài; Docker user/admin chạy trên EC2, image pin digest ở Harbor.
- Gemini thật qua API public: nhận diện ảnh, hóa đơn, chat; Soạn ngày và import
  xác nhận/idempotent retry thành công. Chi tiết trong REPORT backend.
- Android: 21/21 bài emulator, 37/37 unit tests; lint và release R8 build pass.
- Camera hệ thống emulator trả ảnh; hóa đơn giữ lượng/đơn vị/hạn qua recreate,
  nhập một lần; chat có consent, giữ câu hỏi khi lỗi và thử lại được.
- Trong 21 bài Android, backend/database là local thật, Gemini được stub.
- APK public cuối đã cài và thao tác UI hai cổng: backend từ chối tài khoản
  không tồn tại đúng cách, không lỗi DNS/TLS. Không tạo tài khoản production.

## Phần cần điều kiện bên ngoài

1. **Điện thoại thật:** kết nối USB, bật USB debugging và xác nhận quyền trên
   điện thoại; chưa có bằng chứng camera/picker trên thiết bị vật lý.
2. **Phát hành release:** cần keystore của chủ ứng dụng. APK release hiện chưa ký;
   không dùng debug key để giả thành bản phát hành, không gửi keystore qua chat.
3. **Email/SMS/push:** SMTP trước đó bị từ chối; Twilio/FCM chưa đủ credentials.
   Chưa thể cam kết gửi thật. Cấu hình bí mật trực tiếp trên server, không vào APK.
4. **Git:** `.git` trỏ repo gốc đã không còn trên máy. Giữ nguyên source hiện tại;
   cần phục hồi repo gốc từ backup hoặc quyết định tạo repo độc lập trước commit/push.

## Vận hành backend

- Hướng dẫn: `../food-completion-backend/docs/container-deployment.md`.
- Thư mục EC2: `/home/ubuntu/food-container-deploy`.
- Không restart PM2 cũ khi container chiếm port 3000/3010.
- Thay environment cần recreate container; thay code cần build/push/pull image.
- Không chạy `down -v`, không xóa PostgreSQL hoặc dữ liệu cá nhân để kiểm thử.
- Các quyết định và lịch sử kiểm chứng nằm trong `REPORT.md` của cả hai dự án.
