# KhoaFy v1.0.0

## Các nâng cấp lớn trong bản 1.0.0
- **Giao diện Ngang (Car Landscape) tối ưu cho màn hình xe**: Cột trái gồm Ảnh bìa + Thông tin bài hát + Thanh tua & nút điều khiển nằm gọn bên dưới; cột phải dành riêng cho **Hàng chờ (Tiếp theo)** và **Lời bài hát (Lyrics)** chuyển qua lại 1 chạm.
- **Hiển thị đúng nguồn Album đang phát**: Góc trái trên cùng hiển thị `ĐANG PHÁT TỪ • <Tên Album>` thay vì chữ cố định.
- **Quản lý Hàng chờ linh hoạt**: Vuốt ngang bài không thích để hiện thùng rác xóa khỏi hàng chờ và tự động tìm bài mới lấp vào cuối danh sách; bấm mũi tên lên/xuống để kéo bài muốn nghe sớm lên trên.
- **Nhấn giữ Playlist trong Thư viện để xóa**: Giữ lâu vào playlist bất kỳ để xác nhận xóa khỏi máy chủ Mirasonic.
- **Song ngữ Tiếng Việt / English**: Chuyển đổi ngôn ngữ tức thì ngay trong Cài đặt.
- **Tăng tốc phát bài đầu tiên chưa có trong cache**: Dùng chung pool kết nối HTTP/2 nóng (`sharedOkHttpClient`) giữa API và ExoPlayer, hạ ngưỡng khởi phát `bufferForPlaybackMs` xuống `250ms` kèm bật `ConstantBitrateSeeking`.
- **Nhập Playlist từ Spotify & YouTube Music** + nhãn `LOSSLESS` gọn gàng.
