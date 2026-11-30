# KhoaFy v1.7.5 (Native MediaStyle Notification & Lock-Screen Controls While Casting via Google Cast / DLNA)

## Sửa lỗi trong v1.7.5
- **Giữ đầy đủ bảng điều khiển thông báo (Notification & Màn hình khóa) khi đang Cast qua Google Cast hoặc DLNA**:
  - Thêm `RemoteCastNotificationManager` dùng `MediaSession` + `Notification.MediaStyle` gốc của Android để tự động hiển thị thẻ điều khiển nhạc đầy đủ (ảnh bìa, tên bài, tên ca sĩ + tên loa đang Cast, thanh tiến trình tua được và các nút **Trước / Phát-Tạm dừng / Tiếp / Ngắt Cast**) khi đang phát qua Google Cast (Nest Hub, loa thông minh, TV) hoặc loa DLNA (Edifier MS50A).
  - Tắt thông báo mặc định chưa cấu hình của Google Cast SDK trong `CastOptionsProvider` để tránh xung đột hoặc trùng lặp thông báo; khi tắt Cast tự động trả quyền điều khiển mượt về trình phát nội bộ.
