# KhoaFy v1.7.0 (Hi-Res HDD Library Tab + Fix Missing MiniPlayerBar on Resume)

## Nâng cấp trong v1.7.0
- **Thêm tab `Chất lượng cao` (Kho nhạc ổ cứng HDD) trong mục Thư viện**:
  - Duyệt toàn bộ album trong ổ cứng nội bộ theo thứ tự Alphabet (A → Z) kèm thanh nhảy nhanh chữ cái (`Tất cả`, `A`..`Z`, `#`).
  - Ô tìm kiếm riêng 0ms chỉ tìm nội bộ trong HDD (album, nghệ sĩ, bài hát — hỗ trợ gõ không dấu tiếng Việt).
- **Sửa triệt để lỗi mất thanh phát nhạc (MiniPlayerBar) khi thoát ra mở lại app**:
  - Chuyển `PlayerStateHolder` sang dạng singleton toàn tiến trình (`getInstance`) để Android/HyperOS không xóa trạng thái bài đang phát mỗi khi tái tạo Activity.
  - Tự động đồng bộ lại bài đang phát, hàng chờ và vị trí giây trực tiếp từ `KhoaFyPlaybackService` (`syncStateFromController`) khi kết nối lại hoặc quay lại app (`onResume`), kể cả khi nhạc được phát từ màn hình khóa hay Android Auto.
