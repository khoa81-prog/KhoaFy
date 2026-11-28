# KhoaFy v1.3.2 (Fix Quick Picks Disappearing + Safe Home Cache)

## Sửa lỗi trong v1.3.2
- **Khắc phục triệt để lỗi mất mục "Gợi ý nghe nhanh"**: Không ghi đè dữ liệu Trang chủ đang có bằng danh sách rỗng khi API `getRandomSongs.view` bị nghẽn/timeout lúc tải song song; đồng thời bổ sung nguồn dự phòng thông minh từ nhạc yêu thích, nhạc Lossless và lịch sử nghe để lưới **Gợi ý nghe nhanh 4 hàng × 5 cột** luôn hiển thị đầy đủ 20 bài.
