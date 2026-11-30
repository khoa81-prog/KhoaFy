# KhoaFy v1.7.4 (Fix Local HDD Library Search — Punctuation-Insensitive + Hybrid Server HDD Search)

## Sửa lỗi trong v1.7.4
- **Sửa lỗi tìm kiếm trong tab `Chất lượng cao` (Hi-Res / HDD) bỏ sót bài hát có sẵn trên ổ cứng**:
  - **Bỏ qua dấu gạch nối và dấu câu** khi so khớp nội bộ (ví dụ gõ `unbreak my heart` sẽ khớp ngay cả `Un-Break My Heart` lẫn `Unbreak My Heart`, gõ `cant` khớp `Can't`).
  - **Tìm kiếm lai nội bộ + máy chủ HDD (`searchHddOnServer`)**: Kết hợp kết quả 0ms từ bộ nhớ đệm trên máy với truy vấn trực tiếp kho HDD trên Navidrome (lọc chặt chỉ giữ nhạc ổ cứng, không lẫn YouTube) để đảm bảo không bao giờ bỏ sót bất kỳ bài hát, album hay ca sĩ nào có trong ổ cứng.
