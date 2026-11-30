# KhoaFy v1.6.4 (PlayQueue Sync Toggle Default OFF + Anti-Spam Smart Radio)

## Nâng cấp trong v1.6.4
- **Công tắc bật/tắt `Đồng bộ hàng chờ` (Mặc định TẮT)**:
  - Thêm công tắc bật/tắt trực tiếp trong **Cài đặt → Phát nhạc**. Mặc định để **Tắt** để không tự đồng bộ và không hiện thẻ nhắc *Tiếp tục nghe từ thiết bị khác* gây phiền. Khi cần chỉ việc gạt bật lại.
- **Sửa thuật toán Radio thông minh cho mục `Đã phát gần đây` & `Radio bài hát` (Chống spam rác YouTube)**:
  - Bấm bài hát trong **Đã phát gần đây** luôn tự động khởi chạy Radio đúng gu bài đó.
  - Tự động phát hiện và loại bỏ các kênh rác / nhạc AI spam chiếm hàng chờ (khi 1 nghệ sĩ lạ chiếm ≥ 30% danh sách hoặc tiêu đề gắn emoji spam), giới hạn tối đa **2 bài / mỗi nghệ sĩ tương tự**.
  - Trộn mượt ~45% bài hay nhất của chính ca sĩ gốc (`getTopSongs.view`) xen kẽ ~55% các nghệ sĩ tương tự sạch để giữ trọn mạch cảm xúc của bài đang nghe.
