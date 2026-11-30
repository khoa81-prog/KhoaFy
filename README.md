# KhoaFy v1.7.12 (Configurable LRCLIB Synced Lyrics Integration)

## Nâng cấp trong v1.7.12
- **Tích hợp tùy chọn bật/tắt `Lời bài hát trực tuyến (LRCLIB)` trong Cài đặt → Phát nhạc & Chế độ lái xe**:
  - Mặc định bật (`enableLrcLib = true`); có thể bật/tắt linh hoạt ngay trong Cài đặt.
  - Ưu tiên lời bài hát đồng bộ có sẵn trên máy chủ trước; nếu máy chủ chưa có hoặc chỉ có lời tĩnh, ứng dụng tự động truy vấn **LRCLIB (`lrclib.net`)** theo tên bài, nghệ sĩ (tự lọc bỏ các nhãn `[HDD]`, `(Official MV)`, `feat.`...) và thời lượng để tải lời chạy chữ đồng bộ (`syncedLyrics`).
  - Tự động lưu đệm trong bộ nhớ (`LruCache`) để mở lại lời bài hát tức thì 0ms và tự dọn khi bấm Xóa cache trong Cài đặt.
