# KhoaFy v1.8.4 (Playlist Duplicate Prevention + Strictly Source-Isolated Smart Radio for YTM / YouTube / HDD)

## Nâng cấp trong v1.8.4
1. **Chống trùng bài khi thêm vào Playlist (`addSongToPlaylist`):**
   - Kiểm tra danh sách hiện có theo cả ID và tên bài + nghệ sĩ; nếu đã có sẽ chặn không thêm trùng và hiện thông báo *"Bài hát đã có trong danh sách"*.
2. **Tự động phát tiếp theo (20–25 bài) tách biệt tuyệt đối 3 nguồn nhạc (`MusicSource`: YouTube Music / YouTube / HDD):**
   - **YouTube Music:** Khôi phục cơ chế gợi ý thông minh bản `v1.8.1` — chạm vào 1 bài YouTube Music tự tạo 20–25 bài tương tự **chỉ từ YouTube Music**.
   - **YouTube:** Chạm vào 1 bài YouTube tự tạo 20–25 bài tương tự **chỉ từ YouTube**.
   - **Ổ cứng HDD:** Áp dụng cơ chế tương tự **chỉ từ HDD** (ưu tiên cùng nghệ sĩ trên HDD, tiếp đến cùng thư mục chủ đề và thể loại/thập niên trên ổ cứng) — **tuyệt đối không trộn lẫn** nguồn nhạc.
3. **Lọc sạch bài lạc nghệ sĩ trong `Thông tin Album` (`AlbumInfoSheet` & `getAlbumSongs`) và tối ưu tìm kiếm Thư viện chất lượng cao (HDD).**
