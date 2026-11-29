# KhoaFy v1.5.1 (Turbo Artist Page Loading — From 60s Down to ~1s + 0ms RAM Cache)

## Nâng cấp trong v1.5.1
- **Tăng tốc độ mở trang Nghệ sĩ (`getArtistSongs`) nhanh gấp 40–60 lần**:
  - Gỡ bỏ vòng lặp tuần tự gọi 10 lần `getAlbum.view` sau khi đã có đủ kết quả từ `getTopSongs.view` (nguyên nhân khiến Mirasonic phải chạy 10 luồng Radio + lọc ngôn ngữ nối tiếp mất gần 1 phút).
  - Bổ sung bộ nhớ đệm RAM `10 phút` theo từng nghệ sĩ (`artistSongsCache`) để bấm lại nghệ sĩ đã xem mở tức thì `0ms`.
  - Khi cần bổ sung thêm bài hát (`< 15 bài`), chạy song song `getArtist.view` (tối đa 4 album thật, có giới hạn timeout, bỏ qua các album đơn ảo của YouTube) cùng `searchOnline`.
- **Hiển thị tức thì đầu trang Nghệ sĩ khi đang nạp**: Khi bấm vào nghệ sĩ, ảnh bìa, tên ca sĩ, nút Quay lại và nút Thả tim hiện lên ngay lập tức thay vì màn hình đen trống trơn chờ xoay vòng.
