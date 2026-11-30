# KhoaFy v1.7.6 (Configurable Local Audio Cache: 256 MB / 512 MB / 1 GB)

## Nâng cấp trong v1.7.6
- **Tùy chọn dung lượng bộ nhớ đệm nhạc trên máy (`Local Audio Cache`) trong Cài đặt**:
  - Hỗ trợ chọn nhanh 3 mức **256 MB**, **512 MB (mặc định)** và **1 GB** ngay trong mục **Cài đặt → Bộ nhớ đệm & Tăng tốc phát**.
  - Dùng bộ dọn cache động (`DynamicLruCacheEvictor`) áp dụng ngay lập tức mà không cần khởi động lại app (nếu giảm mức từ 1 GB xuống 256 MB sẽ tự dọn bớt các bản đệm cũ nhất ngay lập tức).
