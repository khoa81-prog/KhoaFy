# KhoaFy v1.8.2 (Fix Mixed-Artist HDD Album Tracks + Smarter High-Quality HDD Search)

## Nâng cấp trong v1.8.2
- **Tự động lọc sạch bài hát lạc nghệ sĩ khi mở Album HDD (`getAlbumSongs`):** Khi mở album của một nghệ sĩ cụ thể (ví dụ *Best Of (Collector) — Christophe*) mà máy chủ gom nhầm các file FLAC rời của nghệ sĩ khác (như Taylor Swift, Trường Vũ, Michael Bolton, Céline Dion...) do nằm chung thư mục/thẻ tag, KhoaFy sẽ tự động phát hiện và **chỉ giữ lại các bài hát đúng nghệ sĩ của album đó** (vẫn giữ nguyên các album tổng hợp `Various Artists` / `Nhiều ca sĩ` / `Tuyển tập`).
- **Tối ưu tìm kiếm trong Thư viện chất lượng cao (HDD):**
  - Mở rộng tìm kiếm theo cả **thể loại (`genre`)** và **tên thư mục lưu trữ (`path`)** trên ổ cứng (tìm `"nhạc Pháp"`, `"Bolero"`, `"Nhac Phap"`... ra chuẩn hơn).
  - Bổ sung bộ lọc kiểm tra từ khóa cho kết quả trả về từ máy chủ (`searchHddOnServer`) để không bị lẫn bài hát không liên quan.
