# KhoaFy v0.8.0 (Notification Tap Fix + Smart Radio Autoplay)

## Nâng cấp trong v0.8.0
- **Sửa lỗi bấm vào thanh thông báo không mở app**: Gắn `setSessionActivity(PendingIntent)` cho `MediaSession`, bấm vào thẻ thông báo sẽ mở thẳng vào màn hình Đang phát của KhoaFy.
- **Tự động phát nhạc tương tự (Smart Radio / Autoplay)**: Khi tìm kiếm và phát một bài bất kỳ (ví dụ *Always Somewhere - Scorpions*), KhoaFy phát ngay lập tức rồi tự động gọi API `getSimilarSongs2` (kèm dự phòng theo nghệ sĩ) để nối thêm 25 bài tương tự vào hàng chờ và tự tải ngầm sẵn bài tiếp theo.
- **Tùy chọn bật/tắt Autoplay Radio** ngay trong màn hình Cài đặt (mặc định bật sẵn).
