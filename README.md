# KhoaFy v1.7.2 (Auto-Play APE/WV/DSD/WMA + Auto-Fetch Missing Artwork + Admin-Only Delete HDD Track)

## Nâng cấp trong v1.7.2
1. **Hỗ trợ phát mượt các định dạng lạ trên HDD (`.APE`, `.WMA`, `.WV`, `.DSF`, `.DFF`, `.AIFF`, `.TAK`, `.MPC`)**:
   - Android ExoPlayer không có bộ giải mã `.APE` (Monkey's Audio) tích hợp sẵn. Bản `v1.7.2` tự động nhận diện các định dạng này (`requiresServerTranscode`) và yêu cầu Navidrome chuyển mã trực tiếp sang luồng **MP3 320kbps** chuẩn (`format=mp3&maxBitRate=320`) để phát mượt trên điện thoại, màn hình xe, Android Auto và cả loa DLNA / Chromecast.
2. **Tự động tìm & tải ảnh bìa (Artwork) khi phát hiện bị thiếu (`MissingArtworkResolver`)**:
   - Tự dọn tên bài (`Side A -`, `CD1`, `[HDD]`...) và tải ảnh bìa **600×600** từ **iTunes Search API** (dự phòng **Deezer API**), lưu đệm trên máy cho các lần mở sau.
3. **Xóa nhạc vĩnh viễn trên ổ cứng HDD (Chỉ riêng tài khoản `admin`)**:
   - Nhấn giữ bài hát HDD (hoặc nút 3 chấm trong hàng chờ) để xóa vĩnh viễn file trên ổ cứng qua cổng `deleteHddSong.view` trên Mirasonic.
