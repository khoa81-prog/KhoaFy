# KhoaFy v1.8.7 (Fix Smart Auto-Radio Queue Filling on Home, Single-Track Albums & Cast/DLNA)

## Sửa lỗi trong v1.8.7
1. **Khôi phục đầy đủ 20–25 bài gợi ý thông minh (Smart Radio) khi bấm bài từ Trang chủ & Tìm kiếm:**
   - Sửa lỗi phân loại `musicSource` quá cứng ở bản `1.8.4–1.8.6` khiến các bài YouTube Music / YouTube có tiền tố ID hoặc thẻ `genre` khác nhau bị lọc sạch (làm hàng chờ chỉ còn 5–6 bài của đúng 1 kênh như *Nhạc Không Lời Hải Ngoại*).
   - Giữ ranh giới tách biệt tuyệt đối **HDD ↔ Online** (không bao giờ trộn HDD với YouTube/YTM), đồng thời ưu tiên đúng nguồn phụ (YTM / YouTube) và tự bổ sung đủ 20–25 bài từ bộ máy Radio nếu máy chủ không gắn thẻ phụ.
2. **Tự động nối bài thông minh cho cả Album 1 bài trên Trang chủ & khi phát qua Loa DLNA / Cast:**
   - Khi mở các album đơn 1 bài trên Trang chủ (như *Beautiful In White* hay *Greatest Hits*) rồi bấm Phát, hoặc khi phát 1 bài đơn lẻ lên loa DLNA / Google Cast, ứng dụng tự động gọi Smart Radio nối tiếp 20–25 bài cùng gu (đúng nguồn HDD hoặc Online).
