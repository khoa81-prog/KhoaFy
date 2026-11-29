# KhoaFy v1.4.6 (Adaptive Soft Cover-Art Theme Across Entire App)

## Nâng cấp trong v1.4.6
- **Tự đổi màu toàn app theo Ảnh bìa bài hát (`Tự đổi màu theo Ảnh bìa bài hát ✨`)**:
  - Tự động trích xuất màu nền chủ đạo từ ảnh bìa bài đang phát (`Palette.dominantSwatch` với dự phòng thông minh cho ảnh trắng/đen) và cân chỉnh độ bão hòa + độ sáng HSL dịu mắt (`S: 28–56%`, `L: 56–70%`) để tuyệt đối không gây chói.
  - Chuyển màu toàn bộ nền, thẻ bề mặt, thanh điều hướng, sóng âm và nút bấm mượt mà trong `750ms` (`animateColorAsState`) mỗi khi chuyển bài.
  - Hoạt động đồng bộ trên cả 3 phong cách (**Material You**, **Liquid Glass**, **Cổ điển**) và trên mọi thiết bị (Xiaomi lẫn màn hình xe BYD M6) mà không bị phụ thuộc vào bảng màu hệ thống.
