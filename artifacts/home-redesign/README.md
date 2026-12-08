# Bàn giao giao diện Trang chủ Vinmark — 12/11/2026

Phạm vi: Trang chủ native Android Java/XML và thành phần trực tiếp phục vụ Trang chủ. Không thêm API, bảng dữ liệu, chiến dịch, món ăn hoặc luồng mua hàng mới.

## Thiết kế và dữ liệu

- Logo lấy từ web: public/assets/clients/img/logo4.png. Màu gốc #80B500; xanh đậm cho chữ/nút để tăng tương phản; nền tint xanh nhạt.
- Header gradient, trạng thái hệ thống chữ trắng, sổ địa chỉ hiện có, địa chỉ mặc định rút gọn khi dài.
- Menu mở màn hình danh mục; tìm kiếm dùng SearchActivity hiện có.
- Danh mục lấy từ API. Hiện có Tất cả, Rau củ, Trái cây; không tự tạo thêm để đủ 5 mục. Hàng có thể cuộn ngang khi dữ liệu tăng.
- Sản phẩm hiển thị hai thẻ và một phần thẻ tiếp theo, ảnh fitCenter, giá VND và đơn vị từ API, yêu thích dùng WishlistManager cũ. Trạng thái tải dùng progress indicator; có thông báo lỗi và thử lại.
- Nổi bật / Mới nhất tái sử dụng danh sách cũ; sửa sắp xếp ID số cho Vinmark. API không có soldCount nên đổi nhãn Bán chạy thành Nổi bật để không khẳng định xếp hạng doanh số.
- Thanh đáy Trang chủ / Đơn hàng / Giỏ hàng / Tài khoản mở các màn hình sẵn có. Danh mục chuyển lên Menu; thông báo vẫn truy cập từ Tài khoản.
- Không dựng Hôm nay ăn gì, Mua nguyên liệu, Flash Sale, Chợ 5K, cam kết đổi trả hoặc badge giảm giá giả. API catalog hiện không cung cấp món ăn, chiến dịch hay giá giảm riêng.

## File chính (tính từ thư mục MUSE_Android)

- app/src/main/java/com/project/muse_android/home/HomeFragment.java
- app/src/main/res/layout/fragment_home.xml
- app/src/main/java/com/project/adapters/ProductAdapter.java (TYPE_HOME riêng)
- app/src/main/java/com/project/adapters/CategoryAdapter.java (homeStyle riêng)
- app/src/main/res/layout/item_home_product.xml
- app/src/main/res/layout/item_home_category.xml
- app/src/main/java/com/project/muse_android/main/MainActivity.java
- app/src/main/res/layout/activity_main.xml
- app/src/main/res/menu/vinmark_bottom_nav.xml
- app/src/main/res/values/home_tokens.xml
- app/src/main/res/color/home_tab_text.xml, vinmark_nav_color.xml
- app/src/main/res/drawable/bg_home_*.xml, vinmark_logo.png

## Kiểm tra thực tế

- :app:assembleDebug và :app:testDebugUnitTest thành công; 1 unit test hiện có, 0 lỗi. Không coi unit test này là kiểm thử UI.
- Cài cập nhật APK thành công trên RMX2205 qua ADB.
- API danh mục HTTP 200; ảnh, tên, giá, đơn vị, địa chỉ mặc định và trạng thái yêu thích đã hiển thị trên điện thoại.
- Mở đúng màn hình: Menu/danh mục, Rau củ, tìm kiếm, sổ địa chỉ, Đơn đã mua, giỏ hàng, tài khoản, chi tiết sản phẩm.
- Tab Mới nhất có trạng thái selected; vuốt ngang đổi sản phẩm đang nhìn thấy sang Kiwi xanh, Ổi lê Đài Loan, Đu đủ ruột đỏ.
- Không ghi nhận AndroidRuntime crash trong log kiểm tra.
- Ảnh: artifacts/home-redesign/home-phone.png. Điện thoại 1080x2400, density 437, rộng xấp xỉ 395dp.
- Chưa kiểm tra trực quan riêng 360/430dp: điện thoại từ chối wm density vì thiếu WRITE_SECURE_SETTINGS. Mật độ vẫn 437 như ban đầu. Chưa kiểm thử xoay ngang, font phóng lớn, dark mode và trạng thái lỗi mạng trên thiết bị.
- Không thực hiện đặt hàng, sửa địa chỉ hoặc thay đổi yêu thích trong lượt kiểm tra này.

APK: app/build/outputs/apk/debug/vinmark-usb-debug.apk. Bản debug này dùng http://127.0.0.1:8000 và cần adb reverse tcp:8000 tcp:8000.
