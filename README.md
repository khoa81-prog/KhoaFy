# KhoaFy v1.7.10 (Fix Blank/Black Screen After Login in Aurral Tab)

## Sửa lỗi trong v1.7.10
- **Sửa triệt để lỗi màn hình đen sau khi đăng nhập Aurral trong tab `Aurral`**:
  - Gán tường minh `ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)` cho `WebView` bên trong Jetpack Compose `AndroidView` (khắc phục lỗi trang web SPA dùng `height: 100vh` bị sập chiều cao về `0px` chỉ còn nền đen sau khi chuyển từ trang đăng nhập vào trang chính).
  - Loại bỏ chuỗi `; wv)` khỏi User-Agent để Cloudflare và Aurral nhận diện giống hệt trình duyệt Chrome Mobile.
  - Bổ sung thanh báo lỗi JS/mạng (kèm nút **Tải lại** xóa cache WebView) và nút **Mở bằng trình duyệt** ngay trên thanh công cụ Aurral.
