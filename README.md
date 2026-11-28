# KhoaFy v1.3.4 (Fix Multi-Account Isolation on Logout/Switch)

## Sửa lỗi trong v1.3.4
- **Tách bạch hoàn toàn dữ liệu khi Đăng xuất / Đổi tài khoản (`resetForAccountSwitch`)**: Khi bấm *Đăng xuất*, KhoaFy tự động dọn sạch lịch sử nghe cục bộ (*Đã phát gần đây*), lịch sử tìm kiếm, hàng chờ đang phát, danh sách bài yêu thích, danh sách playlist đã ẩn và cache Trang chủ của tài khoản cũ.
- **Khóa file cache Trang chủ theo từng tài khoản (`url|username`)**: Ngăn tuyệt đối việc tài khoản member mới đăng nhập nạp nhầm file `khoafy_home_cache.json` của tài khoản admin trước đó.
- **Hiển thị đúng dữ liệu riêng của từng tài khoản**: Luôn cập nhật chính xác danh sách Playlist, Bài hát yêu thích, Album nghe gần đây và Phát nhiều nhất trả về từ Mirasonic cho tài khoản đang đăng nhập (kể cả khi tài khoản member mới chưa có playlist hay bài yêu thích nào).
