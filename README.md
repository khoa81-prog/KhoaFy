# KhoaFy v0.7.0 (Tempus-style Cache + Fast Start + Gapless)

## Nâng cấp trong v0.7.0
- **Phát nhạc tức thì (Fast Start ~0.8s)**: Bỏ bước chờ tải xong ảnh bìa mới phát, chuyển sang OkHttp HTTP/2 tái sử dụng kết nối và hạ ngưỡng khởi phát `bufferForPlaybackMs` xuống 800ms.
- **Đệm trước 1 phút & tải ngầm bài kế tiếp (Tempus-style Cache)**: Dùng `SimpleCache` 512 MB lưu đệm trên ổ đĩa với khóa cố định theo bài hát (tắt app mở lại vẫn ăn cache ngay), đệm trước 60–120 giây cho bài hiện tại và tự tải ngầm bài tiếp theo khi đang nghe.
- **Phát liền mạch không ngắt quãng (Gapless Playback)**: Chuyển bài mượt mà không khựng giữa các bài trong hàng chờ.
