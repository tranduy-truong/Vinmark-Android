# Vinmark Android

Vinmark là ứng dụng Android đặt mua rau củ, trái cây, cá, hải sản và các mặt hàng khác trong danh mục của cửa hàng. Bạn có thể xem hàng, thêm vào giỏ, chọn địa chỉ giao, thanh toán khi nhận hàng hoặc chuyển khoản qua mã QR PayOS, rồi theo dõi đơn ngay trong app.

**Phiên bản trong mã nguồn:** 1.0.20 · **Thiết bị:** Android 7.0 trở lên (API 24) · **Kết nối:** Internet để tải danh mục, đồng bộ tài khoản và đặt hàng.

- [Cửa hàng Vinmark](https://vinmark-etgyfparg4che4d5.eastasia-01.azurewebsites.net/)
- [Mã nguồn Android](https://github.com/tranduy-truong/Vinmark-Android/)
- [Mã nguồn web, API và trang quản trị](https://github.com/tranduy-truong/antoanbaomattmdt/tree/feature/muse-vinmark-catalog)

## Mục lục

- [Bắt đầu sử dụng](#bắt-đầu-sử-dụng)
- [Tính năng theo màn hình](#tính-năng-theo-màn-hình)
- [Thanh toán và theo dõi đơn](#thanh-toán-và-theo-dõi-đơn)
- [Quản trị cửa hàng](#quản-trị-cửa-hàng)
- [Build và cài APK](#build-và-cài-apk)
- [Cấu hình môi trường](#cấu-hình-môi-trường)
- [Cấu trúc mã nguồn và kiểm thử](#cấu-trúc-mã-nguồn-và-kiểm-thử)
- [Xử lý sự cố thường gặp](#xử-lý-sự-cố-thường-gặp)

## Bắt đầu sử dụng

1. Mở **Trang chủ**. Bạn có thể xem danh mục, tìm sản phẩm và thêm vào giỏ ngay khi chưa đăng nhập.
2. Chọn sản phẩm, bấm **Thêm**, chọn số lượng rồi xác nhận. Đơn vị bán nằm cạnh giá hoặc bên dưới giá, tùy màn hình.
3. Mở **Giỏ hàng**. Kiểm tra số lượng, quà tặng, mã giảm giá và tổng tiền.
4. Đăng nhập khi app yêu cầu. Thêm hoặc chọn **Địa chỉ giao hàng** và kiểm tra thông tin người nhận.
5. Bấm **Tiếp tục**, chọn phương thức thanh toán, kiểm tra lại tổng tiền và bấm **Đặt hàng**.
6. Vào **Đơn hàng** để xem trạng thái và các thao tác có thể thực hiện với từng đơn.

### Đăng ký và đăng nhập

- **Đăng ký bằng email:** nhập họ tên, email và mật khẩu. Mở thư kích hoạt của Vinmark rồi quay lại app để đăng nhập.
- **Đăng nhập bằng email:** dùng email đã kích hoạt và mật khẩu Vinmark. Tùy chọn ghi nhớ đăng nhập có trên form.
- **Đăng nhập bằng Google:** bấm **Tiếp tục với Google** rồi chọn tài khoản. Tài khoản Vinmark được tạo qua Google dùng lại nút này cho các lần sau. Nếu email đã được đăng ký theo luồng mật khẩu, đăng nhập bằng mật khẩu hoặc dùng **Quên mật khẩu**.
- **Quên mật khẩu:** nhập email, mở liên kết Vinmark gửi và tạo mật khẩu mới. Liên kết có thời hạn và dùng một lần. Sau khi đổi mật khẩu, hãy đăng nhập lại.

## Tính năng theo màn hình

| Màn hình | Tính năng |
| --- | --- |
| **Trang chủ** | Xem địa chỉ giao mặc định, mở sổ địa chỉ, tìm kiếm, mở danh mục, xem banner đang bật, chuyển giữa **Nổi bật** và **Mới nhất**, thêm hàng từ thẻ sản phẩm. Số cạnh tab Giỏ hàng phản ánh tổng số lượng trong giỏ. |
| **Danh mục** | Mở một nhóm hàng hoặc **Tất cả sản phẩm**. Lọc theo khoảng giá, đơn vị, mức đánh giá và còn hàng. Có thể đổi thứ tự sắp xếp và xóa bộ lọc. |
| **Tìm kiếm** | Tìm theo tên sản phẩm, mở nhanh danh mục, dùng lại hoặc xóa từ khóa gần đây. App phân biệt chưa tìm thấy kết quả với lỗi tải và cho phép thử lại. |
| **Chi tiết sản phẩm** | Xem ảnh, giá, giá gốc và ưu đãi khi có, đơn vị, tình trạng hàng, mô tả, đánh giá và gợi ý sản phẩm. Có thể lưu yêu thích hoặc mở hộp chọn số lượng để thêm vào giỏ. |
| **Giỏ hàng** | Thêm, tăng, giảm hoặc xóa mặt hàng. App kiểm tra tồn kho. Giỏ khách được lưu trên máy và đồng bộ khi đăng nhập nếu các mặt hàng vẫn đáp ứng điều kiện tồn kho. |
| **Ưu đãi** | Xem giá khuyến mãi và quà tặng đủ điều kiện. Nhập mã trong giỏ để kiểm tra và áp dụng, hoặc bỏ mã để tính lại tổng tiền. Giá, tồn kho và ưu đãi cuối cùng do máy chủ xác nhận. |
| **Đơn hàng** | Xem lịch sử, lọc theo trạng thái, xem mã đơn, mặt hàng, địa chỉ, phí và thông tin thanh toán. Hủy đơn hoặc tiếp tục thanh toán khi nút tương ứng xuất hiện. |
| **Tài khoản** | Xem và sửa thông tin cá nhân, ảnh đại diện, số điện thoại và địa chỉ hồ sơ. Có mục cài đặt thông báo của Android, đổi mật khẩu cho tài khoản dùng mật khẩu, yêu thích, đánh giá, liên hệ hỗ trợ và đăng xuất. |
| **Địa chỉ giao hàng** | Thêm, sửa, xóa và đặt địa chỉ mặc định. Có thể mở danh sách từ Trang chủ, Tài khoản hoặc khi đặt hàng. |
| **Yêu thích và đánh giá** | Chạm biểu tượng trái tim để lưu hoặc bỏ lưu sản phẩm khi đã đăng nhập. Vào **Tài khoản → Đánh giá** để xem mục đã đánh giá và các sản phẩm đủ điều kiện viết đánh giá từ đơn hàng. |

## Thanh toán và theo dõi đơn

| Phương thức | Cách thực hiện |
| --- | --- |
| **Thanh toán khi nhận hàng (COD)** | Chọn COD, đặt hàng và thanh toán số tiền hiển thị khi nhận. Kiểm tra trạng thái trong chi tiết đơn. |
| **Chuyển khoản ngân hàng qua PayOS** | Sau khi tạo đơn, mở mã QR để thanh toán. Có thể lưu ảnh QR hoặc sao chép thông tin chuyển khoản trên màn hình. Nếu QR hết hạn và đơn còn đủ điều kiện, bấm **Tạo mã QR mới**. |

Với PayOS, hãy kiểm tra số tiền và nội dung chuyển khoản trước khi gửi. App chỉ hiển thị **Đã thanh toán** khi máy chủ xác nhận. Nếu đã chuyển nhưng đơn còn báo chờ, mở lại chi tiết đơn để kiểm tra và giữ mã đơn để liên hệ hỗ trợ nếu cần.

Trong tab **Đơn hàng**, bạn có thể lọc theo **Chờ xác nhận**, **Đang xử lý**, **Đang giao**, **Hoàn thành** hoặc **Đã hủy**. Trạng thái giao hàng và trạng thái thanh toán được hiển thị riêng.

## Quản trị cửa hàng

Trang quản trị nằm trong dự án web Laravel và yêu cầu tài khoản có quyền. Các dữ liệu được quản trị tại đó dùng chung cho web và app.

- **Danh mục và sản phẩm:** thêm hoặc sửa tên, ảnh, giá, đơn vị và tồn kho của mặt hàng. Danh mục hiện trên app khi có ít nhất một sản phẩm được đặt trạng thái **Còn hàng**.
- **Banner ứng dụng:** tải ảnh, đặt thứ tự và chọn hiển thị hoặc ẩn. Banner trên app phủ ngang màn hình. Ảnh khác tỷ lệ khung được giữ nguyên tỷ lệ và có nền mờ lấp khoảng trống.
- **Khuyến mãi và mã giảm giá:** cấu hình ưu đãi, quà tặng và điều kiện sử dụng mã.
- **Người dùng:** danh sách mới nhất trước, có tìm theo tên/email và chuyển trang. Xóa tài khoản sẽ chặn đăng nhập cũ và giải phóng email để đăng ký lại. Hệ thống giữ đơn hàng đã phát sinh.
- **Đơn hàng và liên hệ:** xem, xử lý đơn theo quyền quản trị và xem yêu cầu hỗ trợ gửi từ khách hàng.

## Build và cài APK

### Chuẩn bị

- Android Studio có hỗ trợ Android Gradle Plugin **9.2.1**, cùng JDK cho Gradle. Bản này đã được build với **JDK 21**.
- Android SDK phù hợp với cấu hình **API 36, minor 1 (36.1)**. Cài qua SDK Manager.
- Git và kết nối Internet để Gradle Wrapper tải dependency lần đầu. Gradle Wrapper trong repo dùng **9.4.1**.

### Lấy mã nguồn

```bash
git clone --depth 1 https://github.com/tranduy-truong/Vinmark-Android.git
cd Vinmark-Android
```

Dùng `--depth 1` để tải phiên bản hiện tại. Các APK và cache trong commit cũ vẫn nằm trong lịch sử Git đầy đủ.

### Chạy bằng Android Studio

1. Mở thư mục `Vinmark-Android` và đợi Gradle Sync.
2. Chọn module **app** và biến thể **debug**.
3. Kết nối điện thoại đã bật **Gỡ lỗi USB**, hoặc chọn máy ảo có Google Play nếu cần thử đăng nhập Google.
4. Chọn thiết bị và bấm **Run**.

### Build bằng dòng lệnh

Windows PowerShell:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

macOS hoặc Linux:

```bash
bash ./gradlew :app:assembleDebug :app:testDebugUnitTest
```

APK nằm tại `app/build/outputs/apk/debug/app-debug.apk`. Kết nối thiết bị và dùng:

```bash
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

APK debug được tạo tại máy và được loại khỏi Git. Nếu Android báo ứng dụng đã cài có chữ ký khác, hãy dùng đúng khóa ký cũ để cập nhật. Có thể build dưới ID ứng dụng khác để cài song song.

## Cấu hình môi trường

| Thuộc tính Gradle | Ý nghĩa |
| --- | --- |
| `vinmarkCatalogUrl` | URL gốc của backend. Giá trị mặc định trong `gradle.properties` trỏ tới Vinmark trên Azure. Có thể ghi đè bằng `-PvinmarkCatalogUrl=https://your-host.example/` khi phát triển. |
| `vinmarkApplicationId` | ID gói Android. Gradle mặc định dùng `com.project.muse_android`. Bản Vinmark thử nghiệm dùng `com.vinmark.shop`. |
| `vinmarkGoogleClientId` | OAuth Client ID loại **Web application** để lấy ID token. Backend phải xác minh token cho cùng client ID. |

Ví dụ build đúng ID gói của bản Vinmark:

```powershell
.\gradlew.bat :app:assembleDebug "-PvinmarkApplicationId=com.vinmark.shop"
```

Android Studio thường tự tạo `local.properties` với đường dẫn Android SDK. Khi nó không tìm thấy SDK, chọn lại SDK Location trong IDE hoặc cấu hình SDK trên máy. Giữ file cấu hình cục bộ, khóa ký và bí mật bên ngoài Git.

### Đăng nhập Google trên bản tự build

1. Xác định **application ID** của bản đang cài và lấy **SHA-1** của chứng chỉ ký bằng tác vụ Gradle `:app:signingReport` với cùng cấu hình build.
2. Trong Google Cloud, cấu hình Android OAuth client với đúng application ID và SHA-1. Android client và Web client dùng cho backend phải thuộc cùng dự án Google Cloud.
3. Cấu hình Web Client ID của app và backend khớp nhau. Dùng tài khoản đủ điều kiện nếu dự án đang ở chế độ Testing.
4. Build và thử lại. Bản clone mới tự dùng khóa debug của Android nếu không có khóa riêng. Nếu phát triển trên bản cài Vinmark trước đó, có thể đặt khóa debug nội bộ phù hợp tại `app/debug.keystore` trên máy.

## Cấu trúc mã nguồn và kiểm thử

Android dùng Java, XML và View Binding. AndroidX Navigation, RecyclerView, ViewPager2 và Material Components phục vụ điều hướng và giao diện. Retrofit, OkHttp và Gson kết nối API Laravel. Glide tải ảnh, Credential Manager xử lý chọn tài khoản Google và ZXing dựng ảnh QR từ dữ liệu thanh toán.

| Vị trí | Nội dung |
| --- | --- |
| [`app/src/main/java/com/project/muse_android/`](app/src/main/java/com/project/muse_android/) | Màn hình và luồng mua hàng, gồm `home`, `search`, `product`, `cart`, `order`, `auth`, `address` và `profile`. |
| [`app/src/main/java/com/project/network/`](app/src/main/java/com/project/network/) | Cấu hình Retrofit và khai báo các API. |
| [`app/src/main/java/com/project/models/`](app/src/main/java/com/project/models/) | Dữ liệu sản phẩm, giỏ, tài khoản, đơn hàng và thanh toán. |
| [`app/src/main/res/`](app/src/main/res/) | Layout XML, điều hướng, màu sắc, icon và tài nguyên ứng dụng. |
| [`app/src/test/`](app/src/test/) | Kiểm thử JVM, gồm luồng chọn và lọc danh mục. |
| [`app/src/androidTest/`](app/src/androidTest/) | Kiểm thử chạy trên thiết bị hoặc máy ảo. |
| [`gradle/`](gradle/) | Gradle Wrapper và danh mục phiên bản dependency. |

Lệnh `:app:testDebugUnitTest` chạy kiểm thử JVM. Để thử luồng mua hàng trên thiết bị, có thể đi theo thứ tự **Trang chủ → Danh mục → Thêm sản phẩm → Giỏ hàng → Địa chỉ → Đơn hàng**. Dùng backend thử nghiệm nếu cần thực sự tạo đơn hoặc thực hiện giao dịch thử.

Repo có một số màn hình từ dự án MUSE đời trước. Tài liệu này mô tả các luồng Vinmark đang mở cho người dùng trong app.

## Xử lý sự cố thường gặp

| Hiện tượng | Cách kiểm tra |
| --- | --- |
| App báo lỗi mạng hoặc chưa tải được hàng | Kiểm tra Internet, thử làm mới hoặc bấm **Thử lại**. Với bản tự build, kiểm tra `vinmarkCatalogUrl` và URL có truy cập được từ điện thoại hay không. |
| Vừa thêm sản phẩm nhưng chưa thấy trên web/app | Kiểm tra admin đã báo lưu thành công, đúng danh mục và trạng thái **Còn hàng**. Mở lại danh mục hoặc tìm theo tên sản phẩm. |
| Không nhận được thư kích hoạt hoặc đặt lại mật khẩu | Kiểm tra đúng email và thư rác. Nếu liên kết đã hết hạn, thực hiện lại yêu cầu phù hợp. |
| Google mở danh sách tài khoản nhưng quay về màn đăng nhập | Với bản tự build, kiểm tra package, SHA-1 của APK và Web Client ID. Nếu app báo email đã tồn tại, hãy dùng mật khẩu Vinmark của email đó hoặc **Quên mật khẩu**. |
| Mã giảm giá không áp dụng được | Kiểm tra điều kiện của mã, sản phẩm đủ điều kiện, thời hạn và giá trị giỏ hàng. |
| Không tạo được đơn hoặc chưa rõ kết quả | Kiểm tra địa chỉ, tồn kho và kết nối. Xem lại tab **Đơn hàng** hoặc dùng nút kiểm tra kết quả trong app trước khi thử đặt lại. |
| QR hết hạn | Vào chi tiết đơn và tạo mã QR mới nếu màn hình cho phép. |
| Repo tải chậm | Dùng lệnh `git clone --depth 1` ở trên để chỉ lấy bản hiện tại. |
