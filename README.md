# KhoaFy v1.3.9 (Turbo Playback & Rolling 2-Track Preload Optimization)

## Tối ưu hiệu suất trong v1.3.9
- **Tách riêng luồng mạng Audio ưu tiên cao (`audioStreamOkHttpClient`)**: Tách hoàn toàn nhóm kết nối HTTP/2 phát nhạc khỏi nhóm tải ảnh bìa & tìm kiếm (`maxRequestsPerHost = 16`), đảm bảo lệnh phát bài mới không bao giờ bị kẹt xếp hàng sau ảnh bìa.
- **Khởi phát siêu nhanh `120ms` & Bộ đệm linh hoạt (`30s–50s`)**: Giảm độ trễ khởi phát từ `200ms` xuống `120ms` và giải phóng băng thông sớm hơn cho tác vụ nạp trước.
- **Tối ưu truyền dữ liệu nội bộ (`Zero-Bloat Binder IPC`)**: Chỉ nhúng dữ liệu ảnh thô (`artworkData`) cho đúng bài đang phát khi gọi `setMediaItems()`, giúp mở playlist dài 50+ bài mượt và tức thì.
- **Nạp trước cuốn chiếu 2 bài kế tiếp (`Rolling 2-Track Preload`)**: Kích hoạt nạp trước sớm hơn (sau `2 giây` phát hoặc `8 giây` đệm) và nạp sẵn phần đầu cho 2 bài kế tiếp liên tục để bấm Next gần như không có độ trễ.
