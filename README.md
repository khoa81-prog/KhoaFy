# KhoaFy v1.8.3 (Smart AI Radio for HDD Tracks + Fix Album Info Sheet & Strict HDD Search)

## Sửa lỗi triệt để trong v1.8.3
1. **Radio thông minh chuẩn YouTube Music cho cả nhạc HDD (`getSimilarSongs`):**
   - Trước đây khi bật Radio từ bài nhạc HDD, máy chủ Navidrome không có dữ liệu tương đồng nên trả về ngẫu nhiên các bài khác hoàn toàn (như nhạc Việt/nhạc Anh lẫn vào nhạc Pháp của Christophe).
   - Từ `v1.8.3`, KhoaFy tự động tìm bài tương ứng trên YouTube Music để mượn bộ máy **AI Radio** thật (gợi ý chuẩn nghệ sĩ cùng dòng nhạc/thập niên), trộn mượt với các bài Lossless cùng nghệ sĩ trên HDD. Nếu mất mạng thì chỉ phát bài cùng nghệ sĩ, tuyệt đối không nhét bài ngẫu nhiên.
2. **Sửa lỗi lẫn nghệ sĩ trong bảng `Thông tin Album` (`AlbumInfoSheet` & `getAlbumSongs`):**
   - Truyền tên nghệ sĩ & tên album vào `AlbumInfoSheet` đồng thời tự đọc thông tin nghệ sĩ trực tiếp từ phản hồi `getAlbum.view`, lọc sạch mọi bài lạc nghệ sĩ/lạc album (như Real McCoy, Fang Jinlong trong album `1964 - 1975` của Christophe).
3. **Siết chặt tìm kiếm Thư viện chất lượng cao (HDD):**
   - Bỏ hoàn toàn nhánh đổ dữ liệu chưa lọc từ máy chủ, sắp xếp kết quả theo độ khớp từ khóa (tên bài → nghệ sĩ → album → thể loại/thư mục) để tìm kiếm trong HDD chuẩn xác và không bị lẫn rác.
