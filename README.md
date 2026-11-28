# KhoaFy v1.3.5 (Per-User Persistent History + 4-Row Swipeable Favorite Songs)

## Nâng cấp trong v1.3.5
- **Lưu lịch sử & dữ liệu riêng biệt cho từng tài khoản trên cùng thiết bị**:
  - Tách khoá lưu trữ theo từng tài khoản (`urlHash_username`) cho *Đã phát gần đây*, *Lịch sử tìm kiếm*, *Danh sách playlist đã ẩn* và *Cache Trang chủ 0ms*.
  - Khi đăng xuất và chuyển qua lại giữa tài khoản admin và member, lịch sử của mỗi người được giữ nguyên độc lập chứ không bị xóa mất.
  - Khi một tài khoản lần đầu đăng nhập trên máy mới (chưa có lịch sử cục bộ), app tự kéo bài từ *Album nghe gần đây* trên Mirasonic để điền sẵn mục *Đã phát gần đây*.
- **Thiết kế lại mục "Bài hát yêu thích" dạng 4 hàng vuốt ngang**: Đồng bộ kiểu hiển thị gọn gàng với *Gợi ý nghe nhanh* (4 hàng × tối đa 5 cột = 20 bài vuốt ngang mượt, giữ nguyên nút *Xem tất cả*).
