# KhoaFy v1.7.3 (Auto-Fetch Missing Cover Art 600×600 + Admin Delete HDD + 0ms HDD Cache)

## Nâng cấp trong v1.7.3 (xây từ bản ổn định v1.7.2, giữ nguyên không transcode APE)
- **Bổ sung lại và nâng cấp bộ tự động tìm ảnh bìa bị thiếu (`MissingArtworkResolver`)**:
  - Tự động cắt bỏ phần nghệ sĩ khách mời dài (`feat.`, `ft.`, dấu phẩy) để tìm chính xác bài gốc (ví dụ `Enrique Iglesias feat. Sean Paul... — Bailando` → tìm `Enrique Iglesias Bailando`).
  - Tự tải ảnh bìa **600×600** từ **iTunes Search API** (dự phòng **Deezer API**) và lưu đệm vĩnh viễn trên máy, áp dụng cho cả màn hình **Đang phát (Now Playing)**, **Thanh MiniPlayer**, **Hàng chờ**, **Danh sách bài hát** và **Album HDD**.
