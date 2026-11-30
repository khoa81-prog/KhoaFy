# KhoaFy v1.7.1 (Full Multi-Page HDD Library Pagination — Beyond Navidrome's 500-Item Cap)

## Sửa lỗi trong v1.7.1
- **Tải trọn bộ hàng ngàn bài hát và album trên ổ cứng HDD (vượt giới hạn 500 mục/lần của Navidrome)**:
  - API `search3.view` của Navidrome giới hạn tối đa 500 album / 500 bài hát cho mỗi lần gọi.
  - Bản `v1.7.1` tự động phân trang và tải song song toàn bộ các trang kế tiếp (`albumOffset`, `artistOffset`, `songOffset` tăng theo từng cụm 500, hỗ trợ tới 5.000 album và 15.000 bài hát), sau đó lưu đệm RAM 15 phút để duyệt A–Z và tìm kiếm nội bộ 0ms đầy đủ 100% kho nhạc HDD.
