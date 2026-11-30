# KhoaFy v1.6.7 (Fix YT / YTM / HDD Source Badge Detection for Mirasonic)

## Sửa lỗi trong v1.6.7
- **Sửa lỗi nhận diện sai nguồn bài hát ở logo mini góc dưới phải**:
  - Trước đây `SourceInfoBadgeButton` chỉ kiểm tra tiền tố `ytm_` / `yt_`, trong khi Mirasonic trả về mã video YouTube 11 ký tự (kèm `coverArt` dạng `yt37_...` và `genre` là `YouTube Music` / `YouTube`), còn nhạc ổ cứng mới có tiền tố `hdd`.
  - Bản `v1.6.7` nhận diện chính xác 100% cả 3 nguồn: **HDD** (xanh ngọc), **YTM** (tròn đỏ có vòng đĩa), **YT** (bo góc đỏ nút Play).
- Thêm `.trashed-*` vào `.gitignore` để tự động bỏ qua tệp rác ẩn của Android khi push qua Termux.
