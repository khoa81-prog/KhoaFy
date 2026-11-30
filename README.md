# KhoaFy v1.7.8 (Block Audiobook/Story Spam & Overly Long Clickbait Titles)

## Nâng cấp trong v1.7.8
- **Chặn triệt để các kênh truyện đọc / audio rác (`Ngọc Anh audio 1 || ...`, `truyện ngắn`, `đêm tân hôn`, `bí mật động trời`, `mẹ chồng`, `ngoại tình`, `phần 1/2`, `chương ...`)**:
  - Tự động chặn mọi bài online chứa mẫu `audio <số>`, kênh có đuôi `audio` hoặc dấu phân cách `||` kiểu tiêu đề truyện rác (vẫn giữ nguyên các nhãn nhạc chuẩn như `Official Audio`, `Hi-Res Audio`).
- **Bộ lọc chặn tiêu đề dài lê thê kiểu câu view (Clickbait Title Guard)**:
  - Tự động loại bỏ các video online có tiêu đề dài từ **75 ký tự** hoặc **14 từ trở lên** mà không có từ khóa âm nhạc rõ ràng (`liên khúc`, `bolero`, `mashup`, `remix`, `live`, `acoustic`, `feat.`...), và chặn cứng các tiêu đề dài quá **115 ký tự** không phải tuyển tập/liên khúc.
