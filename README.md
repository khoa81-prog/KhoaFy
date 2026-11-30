# KhoaFy v1.7.2 (Clean Build: Admin-Only Delete HDD + 0ms Persistent HDD Disk Cache)

## Nâng cấp trong v1.7.2 (xây trực tiếp từ bản ổn định v1.7.1, bỏ hoàn toàn transcoding APE)
1. **Xóa vĩnh viễn nhạc trên ổ cứng HDD (Chỉ dành riêng cho tài khoản `admin`)**:
   - Nhấn giữ bài hát HDD (hoặc bấm nút 3 chấm trong hàng chờ) để hiện mục màu đỏ **Xóa vĩnh viễn khỏi ổ cứng HDD** kèm hộp thoại xác nhận đường dẫn tệp.
   - Ẩn hoàn toàn với mọi tài khoản bạn bè.
2. **Lưu đệm vĩnh viễn kho nhạc HDD xuống bộ nhớ máy + chống treo ANR**:
   - Toàn bộ danh sách 900+ album và 6.400+ bài hát HDD được lưu vào cache nội bộ sau lần tải đầu tiên; các lần mở sau hiện ngay tức thì **0ms** (tự làm mới ngầm sau 6 tiếng hoặc khi bấm nút Làm mới).
   - Toàn bộ khâu đọc JSON, sắp xếp A–Z và tìm kiếm HDD được chuyển sang luồng nền (`Dispatchers.Default` / `Dispatchers.IO`), khắc phục dứt điểm lỗi `KhoaFy không phản hồi`.
