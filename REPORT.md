# Android completion — 11/12/2026

## Android 1.3.1 + User Web — 14/12/2026

- Đã sửa song song hai nền tảng; quy ước này ghi trong `AGENTS.md`.
- Bỏ bộ chọn vùng miền/Việt–nước ngoài ở Món ngon, Yêu thích, Soạn ngày,
  Khẩu vị. Request dùng ALL/all; Home cũng không ép VIETNAMESE.
  Không xóa dữ liệu phân loại/Admin hoặc API tương thích cũ.
- Chi tiết món có toolbar “Quay lại”, giữ back stack về danh sách đã tìm;
  mở độc lập thì fallback Món ngon. Các màn con đã có toolbar back; Home không có.
- **Không còn trong tủ** bắt chọn lý do, không mặc định đã ăn; retry giữ UUID/body.
- **Dọn nhóm [đang xem]** chỉ xóa lô đang hiển thị theo nhóm/tìm kiếm/lọc hạn.
  Tất cả mới dọn toàn tủ (nếu không lọc phụ). Xác nhận ghi số lô, tên nhóm,
  yêu cầu gõ XÓA; snapshot endpoint `/api/fridge/clear` không xóa lô mới/đã đổi.
- Kết quả cuối: **35/35 instrumentation emulator**, **42/42 unit**,
  debug/release R8 build và lint pass; contract **110/118** khớp.
  Local HTTP/PostgreSQL thật, Gemini test stub, không gọi AI trả phí.
- Test đầu có selector trùng/search debounce, rồi rate limit khi chạy lặp DB;
  đã sửa test và chạy lại toàn bộ 35 bài trên DB test riêng mới, không nới
  rate limit production. `.emulator/navigation-full-instrumentation.txt`.
- APK public debug 1.3.1/versionCode 5:
  `../food-delivery-navigation-20261214/BepNha-1.3.1-public-debug.apk`;
  SHA-256 `8c332acf96e4f7fe672c4d78f7965b022a79ac2bafd564b4cf829daab776af44`.
  DEX đã kiểm hai HTTPS public, không có URL emulator. Debug-signed để cài thử,
  không phải release phát hành; chưa có khóa chủ ứng dụng/điện thoại vật lý.
- Backend/Web đã deploy `user-web-20261214-4` sau khi có kết nối lại; public
  browser smoke pass. Tài khoản người dùng cung cấp chỉ xem dữ liệu, không dùng
  cho test ghi. Public APK smoke chưa hoàn tất: đầu tiên timeout mạng, lần sau
  helper UI không tìm thấy login control; không coi là đã chứng minh login public
  trên APK. Native 35/35 kiểm tra API local thật, APK public đã xác minh URL trong DEX.
- Ảnh emulator với tài khoản/fixture test:
  [Back chi tiết món](docs/evidence/recipe-back-131.png),
  [Xác nhận dọn đúng nhóm trái cây](docs/evidence/clear-group-131.png).

## Bằng chứng chat hai phía — 14/12/2026

- Source `AiChatActivity.java:97–104`: user căn END, AI căn START, có nhãn
  Anh/Bếp; nền user soft_green, nền AI card; bo góc, rộng tối đa 80% màn hình.
- Chạy lại riêng `chatHistorySurvivesCloseAndIsAccountScoped`: **OK (1 test)**.
  Ngoài kiểm tra nội dung/lưu mã hóa/tách tài khoản/mở lại hai lần, test xác nhận
  tọa độ thật: bong bóng user nằm bên phải AI và phản hồi nằm dưới câu hỏi.
- [Ảnh mới chụp từ emulator](docs/evidence/chat-two-sided-20261214.png) có cả hai
  tin nhắn; [log kiểm thử](docs/evidence/chat-two-sided-20261214-test.txt).
  Nội dung được nạp vào lịch sử bằng fixture kiểm thử, không phải lời đáp Gemini
  live. Không sửa giao diện hay gọi nhà cung cấp AI trong bước xác minh này.

## Backend chuyển sang Azure — 14/12/2026

- Backend 1.3.0 đã dựng mới trên Azure theo yêu cầu bỏ dữ liệu AWS cũ.
- Giữ nguyên `https://api.hminhtri.cloud/` và
  `https://admin-api.hminhtri.cloud/`; APK 1.3.0 không cần đổi URL.
- Public User/Admin health trả `azure-fresh-20261214-1`. API soạn ngày
  GET/PUT, xếp thực đơn tự động, nấu thiếu kho và retry đã smoke qua HTTPS thật.
- Đây là **database mới**: cần đăng xuất phiên AWS cũ và đăng ký lại.
  Không có tài khoản admin mặc định, chỉ cấp quyền cho tài khoản chủ dự án xác nhận.
- Không sửa lại giao diện đã hoàn thành; kết quả Android 33/33 instrumentation,
  39/39 unit bên dưới thuộc lần kiểm thử bản 1.3.0 trước, không phải chạy lại trên
  Azure. Lần này kiểm thử backend Azure qua HTTP/HTTPS, không gọi AI production.
- Đã cài lại **APK public 1.3.0** trên emulator và chạy `tools/public-apk-smoke.py`:
  cả User/Admin nhận đúng phản hồi HTTPS từ backend với tài khoản không tồn tại.
  SHA-256 vẫn là `56826686a4ca3da00e9d5235526c00ece211dd594e88ede2b753c7bbca31fc36`.
  Contract checker pass 109/117; structure checker pass 59 Activities.

## Bản 1.3.0 — theo phản hồi bổ sung 13/12/2026

- Nấu thiếu nguyên liệu vẫn ghi lịch sử, gửi allowMissing; chỉ trừ phần kho
  thật còn hạn và rõ lượng. Không bắt chọn ít nhất một lô khi đã dùng đồ ngoài tủ.
- Scan mặc định không chọn hết; checkbox từng dòng, bộ đếm số chọn/tổng,
  nút sửa bút nhỏ. Nhận 5 dòng nhưng chọn 2 chỉ validate/import đúng 2 dòng.
- Home/list món bỏ thẻ ảnh lớn và nút phụ; chi tiết chuyển thao tác phụ vào menu.
- Một nút chọn Việt/quốc tế, phân loại checkbox ngang; tìm bằng icon kính lúp.
  Bộ lọc cuộn cùng món, bỏ nút Tải thêm; tự tải khi cuộn cuối.
- Lịch tuần 7 ô ngày và chỉ hiện món của ngày đang chọn, không dàn cả tuần
  thành hàng chục thẻ/nút. Dữ liệu tuần tải đủ mọi trang.
- VersionCode 4/versionName 1.3.0. Quyết định và bằng chứng production:
  [`../food-completion-backend/docs/usability-1.3.md`](../food-completion-backend/docs/usability-1.3.md).
- Backend production đã deploy `usability-20261213-1`, có random-plans-v1 và
  partial-cooking-v1. Không còn blocker API thiếu của các mục lịch sử bên dưới.
- **33/33 instrumentation tests pass**, gồm scan 5→2, nấu không kho, list món
  gọn và lịch chọn ngày. Dùng HTTP/PostgreSQL thật, Gemini transport giả lập,
  không phải kiểm tra OCR production. Sau sửa mũi tên và giữ thứ khi chuyển
  tuần, bài lịch pass lại **1/1**; vault test pass lại **1/1**.
- **39/39 unit tests**, lint/debug/release build pass; contract checker
  **109** khai báo/**117** method-path khớp. Structure checker pass.
  Đã xem ảnh Home, list món, scan chọn 2/5 và lịch tuần; mũi tên tuần hiển thị
  đúng và kiểm thử chuyển tới/lùi tuần trở lại ngày đã chọn.
- Chưa có thiết bị vật lý/khóa ký release chủ sở hữu; bản release chưa ký,
  bản debug ký để cài thử. Lịch sử chat vẫn lưu mã hóa tại máy theo tài khoản.
- APK public cuối đã cài lên emulator và smoke test đăng nhập User/Admin:
  cả hai nhận đúng phản hồi từ backend HTTPS (tài khoản không tồn tại bị từ chối).
  Không tạo tài khoản thật/không gọi AI. SHA-256 debug:
  `56826686a4ca3da00e9d5235526c00ece211dd594e88ede2b753c7bbca31fc36`.
- Bộ bàn giao: `/Users/huynhminhtri/project/food-delivery-1.3.0-20261213`,
  gồm APK debug cài thử, release chưa ký, báo cáo và ảnh/kết quả kiểm thử.

## Bản 1.2.0 — chỉnh theo phản hồi dùng thật 13/12/2026

- Bỏ mũi tên back ở Home. Chat như nhắn tin: Anh bên phải/Bếp bên trái, vùng
  nhập dưới cùng, lịch sử cuộn riêng; xóa trong menu, có xác nhận.
- Lưu tối đa 500 tin bằng AES-GCM/Android Keystore, scope theo URL + userId.
  Đóng/mở màn đọc lại, không trộn tài khoản. Chỉ 12 tin gần nhất gửi Gemini;
  không đồng bộ nhiều thiết bị. Không lưu plaintext hoặc bật backup.
- Soạn bữa dùng RecyclerView header cuộn; chỉ toolbar và lưu cố định. Lọc nâng
  cao thu gọn, chip đã chọn không hiện khi rỗng. Giảm chữ/nút ở vùng xem món.
- Hạn dùng có +/− từng ngày, chọn nhanh 1/2/3/7 ngày hoặc bỏ hạn; vẫn lưu ISO
  đúng API, không tự đoán ngày. Dùng ở nhập tủ/scan và form hạn dùng nullable.
- Thêm checkbox từng dòng mua sắm, lưu purchased thật; không tự nhập kho.
  Bỏ thao tác đánh dấu trùng trong menu, nút Hủy/chọn đơn vị/increment lượng trùng.
- VersionCode 3. Quyết định:
  [`../food-completion-backend/docs/usability-1.2.md`](../food-completion-backend/docs/usability-1.2.md).
- Backend mới test 95/95; Admin Web 16/16 pass. Public còn release cũ, generate/
  confirm 404; AWS session expired và SSH IP cũ timeout. Push không thay thế deploy.
- Lượt đầy đủ **30/30 instrumentation pass**: `.emulator/ux-full-instrumentation.txt`;
  **39/39 unit pass**, lint 0 errors/443 warnings, release R8 build thành công.
  28 screenshot emulator trong `.emulator/screenshots/`; đã xem chat hai phía,
  header cuộn để chừa chỗ món, hạn dùng ngày và checkbox đã mua.
- Sửa test chuyển màn chờ root mới bằng UI Automator; không tăng timeout
  hoặc giả response để che lỗi. Preview/confirm thực sự trả 200/201 qua backend test.
- Sau chốt khóa menu xóa khi AI đang trả lời, chạy lại **2/2 bài chat pass**
  (consent/rotation/clear và history/cách ly/mã hóa); `.emulator/instrumentation.txt`.
- APK giao cuối:
  `/Users/huynhminhtri/project/food-delivery-1.2.0-20261213/BepNha-1.2.0-public-debug.apk`.
  SHA-256 `ff3e9048b970ac9bba3123391390db89639434cb855971d975e127f1fd055b8c`.
  Chữ ký debug verify thành công; DEX có hai URL public và không có
  `http://10.0.2.2:`. Cùng thư mục có bản release unsigned cần owner ký và 28 ảnh.

## Cập nhật Git — 13/12/2026

- Metadata repo gốc hiện truy cập lại được; giữ nguyên lịch sử Git.
- Theo yêu cầu anh, sử dụng nhánh `completion/20261211-android` tại
  `https://github.com/hminhtri-cloud/food-management-frontend`.
- Không thêm APK, keystore, google-services.json, `.emulator` hoặc build output.
  APK bàn giao nằm ngoài repo. Push source không đồng nghĩa backend đã deploy.

## Bản đơn giản hóa 1.1.0 — 12/12/2026

- Camera là nút Thêm mặc định trong tủ; nhập tay nằm trong lựa chọn phụ.
- Pet Hỏi Bếp ở góc mở chat, không xin quyền vẽ đè hệ thống; chừa khoảng cuộn
  cuối danh sách để người dùng có thể kéo nội dung khỏi vùng pet.
- Scan dạng dòng ngắn, chọn sẵn tên đã khớp nhưng vẫn xác nhận chung; sửa từng
  dòng trong hộp cuộn dùng được khi bàn phím hiện. Không tự suy đoán lượng.
- Tủ và mua sắm dùng dòng gọn; tủ có nhóm, ẩn hết lượng, một mục Bỏ khỏi tủ.
  Đơn vị trống dùng mặc định danh mục; mẹo chọn tươi trong chi tiết.
- Bếp xếp thực đơn chọn số ngày/bữa, theo tủ hoặc tự do; sau xác nhận mở ngay
  danh sách cần mua. Đã mua đủ chuyển cả snapshot vào tủ, không chỉ trang đầu.
- Gạo/gia vị có sẵn có thể tắt; thêm sắp xếp Hay nấu theo chính người dùng.
- Tên đăng ký giữ dấu tiếng Việt; nút auth nhẹ màu và giảm chữ giải thích.
- VersionCode 2, versionName 1.1.0. Không nhúng Gemini key; hai URL public được
  đặt qua Gradle property, không dùng địa chỉ emulator trong bản giao.

### Kiểm chứng và giới hạn

- Lượt cuối **26/26 instrumentation pass** trên database mới và danh mục thật,
  không skip. Test chờ debounce/HTTP trước click và cuộn tới nguyên liệu để
  tránh click vào view đang được thay hoặc tìm nội dung ngoài màn hình.
  Bằng chứng `.emulator/instrumentation.txt`, 24 ảnh `.emulator/screenshots/`.
  Đã xem lại ảnh tủ 40 mục, scan review và preview thực đơn tuần.
- Backend 94/94 và Admin Web 16/16 pass trên PostgreSQL/HTTP local thật.
- Build cuối version 1.1.0: **39/39 unit tests pass**, lint 0 errors và 440
  warnings; debug + release R8 đều thành công. Hai bài mới kiểm tra đơn vị
  mặc định, không bịa lượng và chỉ chọn sẵn nguyên liệu đã khớp.
- APK public đã kiểm tra hai endpoint trong DEX, không còn URL backend emulator;
  `apksigner verify` chữ ký debug thành công; versionCode 2.
- Bản cài thử:
  `/Users/huynhminhtri/project/food-delivery-1.1.0-20261212/BepNha-1.1.0-public-debug.apk`.
  SHA-256 `2256619b708fbcf0b72c97d45828eaf32fd0289f029b6042eaef5a8c5ac11289`.
  Bản release unsigned cùng thư mục vẫn cần owner ký trước phân phối.
- AI instrumentation dùng transport giả lập, không đại diện Gemini production.
  Camera emulator thật; chưa thử điện thoại vật lý.
- **Chưa deploy backend mới**: AWS lab explicit deny, SSH timeout, API public
  HTTP 530. Cài APK không tự khôi phục server và không tự nạp dữ liệu production.
- Quyết định đầy đủ:
  [`../food-completion-backend/docs/simple-experience.md`](../food-completion-backend/docs/simple-experience.md).
  Quy trình phát hành khi hạ tầng được khôi phục:
  [`../food-completion-backend/docs/simple-experience-release.md`](../food-completion-backend/docs/simple-experience-release.md).

## Lịch sử bản trước

> Emulator bản trước chạy 21/21 instrumentation tests pass, 37/37 unit tests.
> Các dòng thiếu dung lượng bên dưới là lịch sử.

Nhánh `completion/20261211-android`, snapshot từ repo gốc có thay đổi chưa commit.
Không ghi đè repo gốc. Nhật ký quyết định và kiểm chứng backend/frontend tổng hợp:
[`../food-completion-backend/REPORT.md`](../food-completion-backend/REPORT.md).

## Quyết định Android

1. Tách validator email/phone để email thiếu @ không bị báo nhầm là SĐT sai.
2. Lỗi route 404 được giải thích là backend chưa hỗ trợ, không giả dữ liệu hoặc
   giả vờ đã lưu. 404 tài nguyên không bị đổi thành lỗi phiên bản.
3. AI ảnh/hóa đơn dùng cùng màn kiểm duyệt; chat có màn riêng. Không lưu ảnh hoặc
   hội thoại xuống đĩa. Cảnh báo rõ ảnh và nội dung được gửi tới Gemini qua backend.
4. Chụp ảnh qua ứng dụng Camera hệ thống/FileProvider; chọn ảnh qua OpenDocument.
   Không xin quyền đọc toàn bộ thư viện hoặc yêu cầu quyền CAMERA không cần thiết.
5. Lưu nhiều nguyên liệu qua endpoint atomic có Idempotency-Key; retry không tạo
   lô trùng. Không gửi từng POST song song như implementation nhận diện trước.
6. Không đặt API key trong ứng dụng; thiếu key backend phải báo rõ 503.

## Cập nhật triển khai

Backend revision 2 hiện chạy trên domain public. Đã kiểm chứng thật Soạn ngày,
nhận diện ảnh, scan hóa đơn, import xác nhận/chống trùng và chat qua Google Gemini.
Không cần nhúng key vào APK. Chi tiết token/response trong REPORT.md backend.

APK debug build thành công; 37 unit tests, lint và release R8 pass. Chưa chạy
instrumentation/camera thật vì ổ chỉ còn khoảng 3.6 GiB và không có ADB device.
Đây vẫn là giới hạn cần công khai, không thay bằng tuyên bố UI/E2E đã pass.

## Tiếp tục kiểm thử Android sau khi đủ ổ đĩa

- Kiểm tra lại máy: có 9.9 GiB trống, đã khởi động emulator Android API 35 riêng,
  serial `emulator-5580`; không sửa AVD cá nhân.
- Bộ hiện có thực sự chạy đủ **16/16 instrumentation tests pass**, không bỏ qua:
  tủ lạnh thập phân/rotation, thực đơn nhiều bữa, giữ chỗ và nấu, gia đình, mua sắm,
  đánh giá, Admin và phiên đăng nhập. Log:
  `.emulator/instrumentation-baseline16.txt`; đã lấy 15 screenshot.
- Quyết định: thêm 5 bài UI AI, dùng Express/PostgreSQL thật trên database test,
  chỉ thay transport Gemini trong **process fixture** để không tốn quota hoặc
  gửi ảnh Camera emulator tới Google. Không thêm mock endpoint/backdoor production.
  Kiểm thử provider thật vẫn có bằng chứng riêng trong báo cáo backend.
- Quyết định: kiểm tra Camera hệ thống thật của emulator bằng UI Automator;
  picker hóa đơn dùng ActivityMonitor trả URI FileProvider trong bài kiểm thử.
  Không đánh đồng picker mô phỏng hoặc camera ảo với camera vật lý điện thoại.
- Quyết định: xác nhận import một lần, checkbox ban đầu bỏ chọn, tên chưa khớp cần
  chọn chuẩn, rotation không mất draft; chat phải có consent và xử lý lỗi provider.
- Phát hiện filesystem: thư mục gốc `project/foof-management` không còn, nên file
  `.git` trong hai worktree đang trỏ vào metadata không tồn tại. Source hiện tại
  vẫn nguyên vẹn và build được. Không tự phục hồi/xóa hoặc tạo lại repo gốc.
- Lượt AI đầu: 4/5 pass, gồm cả Camera hệ thống thật trên emulator. Bài picker
  hóa đơn lỗi do test giả định `ACTION_OPEN_DOCUMENT` luôn có category OPENABLE;
  AndroidX contract dùng MIME_TYPES và không đảm bảo category đó. Sửa assertion
  theo contract thực tế, không sửa app để chiều test.

### Kết quả cuối lượt tiếp tục

- Đã sửa assertion picker đúng ba MIME types app hỗ trợ: JPEG, PNG, WebP.
- Lượt chạy lặp phát hiện rate limit đăng ký theo IP vẫn tồn tại trong database
  test. Quyết định: fixture tạo sẵn tài khoản riêng cho từng bài AI, vẫn login qua
  HTTP thật; không tăng/tắt rate limit và không xóa bucket để vượt bảo vệ.
- Lượt tổng hợp cuối: **OK (21 tests)**, 21 status pass, 0 skip/failure. Log ở
  `.emulator/instrumentation.txt`, 18 screenshot trong `.emulator/screenshots`.
- Camera hệ thống trên emulator thực sự chụp và trả ảnh qua FileProvider; lượng
  chưa biết để trống, bấm lưu bị chặn nếu chưa nhập. Không tự ghi kho.
- Hóa đơn: chọn ảnh bằng ActivityMonitor, kiểm duyệt 0.5 kg thành **0.75 kg**,
  bỏ qua mục chưa khớp, giữ checkbox/lượng/hạn khi recreate, lưu đúng một lô;
  nút đã lưu vẫn vô hiệu sau recreate. Đây không thay thế phép thử HTTP
  idempotency retry ở backend hoặc thử picker hệ thống trên điện thoại thật.
- Chat: hủy consent không gửi, đồng ý mới gửi; giữ hội thoại qua recreate,
  xóa được; lỗi provider giữ câu hỏi và thử lại được, không thay đổi kho.
- UI dùng backend và PostgreSQL test thật; **Gemini transport được stub**.
  Google Gemini thật trên public API đã kiểm chứng riêng trong REPORT backend.
- Đã build lại artifact với cả hai URL HTTPS public sau integration để không
  giao APK trỏ `10.0.2.2`/port test đã tắt. Chạy lại unit **37/37**, lintDebug,
  assembleDebug và assembleRelease/R8: **BUILD SUCCESSFUL**.
- APK debug: `app/build/outputs/apk/debug/app-debug.apk`,
  SHA-256 `e72d6c30fcd3da0d9c0048a10188bdd2a1dfa31ee4af5edb60a173a15456e926`.
- Release unsigned: `app/build/outputs/apk/release/app-release-unsigned.apk`,
  SHA-256 `2fe765733bd83eab8cc9ac1528665937b028062a06f5765d4f7477ac5e019d2a`;
  cần signing key của chủ ứng dụng để phát hành.

## Kiểm tra bản APK public và bàn giao

- Thêm `tools/public-apk-smoke.py`: chỉ dùng emulator, kiểm tra URL trong DEX
  của chính APK rồi cài và thao tác UI đăng nhập cả User/Admin.
- Đã chạy thành công bằng APK SHA-256 ở trên: hai cổng trả
  **“Thông tin đăng nhập không đúng”** cho địa chỉ ngẫu nhiên `@example.invalid`.
  Xác minh không có lỗi cũ trước bấm gửi để không nhận nhầm lỗi còn sót.
- Không dùng tài khoản thật, đăng ký hoặc gọi AI; chỉ phát sinh request login
  thất bại cùng rate-limit/log bảo mật bình thường. Không thay dữ liệu cá nhân.
- Bằng chứng: `.emulator/public-smoke/result.json`, `user.png`, `admin.png`.
  Không suy luận phép thử này là đăng nhập thành công hay toàn bộ E2E production.
- Kiểm tra cấu trúc chạy lại: **58 Activities**, XML và Java layout refs hợp lệ.
- Cập nhật README đúng đường dẫn completion/trạng thái Docker và thêm HANDOFF.md
  để phân biệt việc đã xong với điều kiện còn thiếu (máy thật, ký release,
  SMTP/Twilio/FCM và metadata Git). Không tự dựng credential hoặc sửa Git.
