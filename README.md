# KhoaFy v1.3.0 (Daily Mix + Equalizer + Volume Normalization + Custom Themes + Hidden YTM Playlist Fix)

## Nâng cấp trong v1.3.0
- **Xử lý dứt điểm lỗi Playlist `[YTM]` tự hiện lại sau khi xóa**: Khi xóa playlist trong Thư viện, KhoaFy vừa gửi lệnh xóa lên Mirasonic vừa lưu vào danh sách ẩn cục bộ (`hiddenPlaylistIds`) để các playlist đồng bộ từ YouTube Music không tự mọc lại (kèm nút khôi phục trong Cài đặt nếu muốn hiện lại).
- **Đồng bộ âm lượng bài hát (Volume Normalization)**: Cân bằng mức âm lượng đồng đều giữa nhạc YouTube Music và nhạc Lossless HDD bằng bộ xử lý `DynamicsProcessing` (MBC + Limiter) / `LoudnessEnhancer` gắn trực tiếp vào phiên âm thanh ExoPlayer.
- **Bộ cân bằng âm thanh Equalizer 5 dải tần trong Cài đặt**: Hỗ trợ 8 chế độ dựng sẵn (*Flat, Bolero/Vocal, Bass Boost, Car/Alpine, Acoustic, Pop, Rock, Jazz*) và 5 thanh trượt tùy chỉnh trực tiếp (`-12 dB` đến `+12 dB`).
- **Chọn màu chủ đạo (Theme) trong Cài đặt**: 7 bảng màu (*Xanh lá, Xanh dương, Xanh ngọc, Cam vàng, Đỏ ruby, Tím hoàng gia, Hồng cánh sen*) đổi màu toàn bộ giao diện ngay lập tức.
- **Tab & Mục Daily Mix mỗi ngày**: Tự động tạo 4 danh sách **Daily Mix 1–4** theo gu nghe nhạc hằng ngày từ lịch sử phát, bài yêu thích và kho Lossless, tự làm mới mỗi ngày.
