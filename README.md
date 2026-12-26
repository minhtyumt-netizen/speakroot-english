# TeaEnglish — Tự Học Tiếng Anh Giao Tiếp Cá Nhân Hóa

Ứng dụng web tự học tiếng Anh giao tiếp dành cho người mất gốc, ưu tiên theo lộ trình thực tế: **Công việc → Giáo dục → Đời sống**.

- **Trang web trực tiếp (GitHub Pages)**: https://teaenglish.mintea.online/

## Học theo chủ đề

- [Văn hóa chào hỏi](https://teaenglish.mintea.online/?topic=basic-greetings) và [Giới thiệu bản thân và công việc](https://teaenglish.mintea.online/?topic=basic-intro) có sáu phần gồm Văn hóa, Từ vựng, Mẫu câu, Ngữ pháp, Nghe nói và Kiểm tra. Mở [tình huống câu lạc bộ sách](https://teaenglish.mintea.online/?topic=basic-intro&scene=4) hoặc [ngữ pháp giới thiệu bản thân](https://teaenglish.mintea.online/?topic=basic-intro&part=grammar) để học thử.
- Trong Văn hóa và Ngữ pháp, Tea dạy hết các tình huống trong phần trước khi đưa câu hỏi. Mỗi bài có mẫu tiếng Anh, nghĩa tiếng Việt và lời giải ngắn. Mở mục bên dưới để xem cách dùng trong ngữ cảnh khác.
- Khi luyện, lần sai đầu có gợi ý. Nếu sai tiếp, đọc lại giải thích rồi thử câu tương tự. Bài kiểm tra cuối chủ đề tính điểm lần trả lời đầu của mỗi câu. Cần ít nhất 4/6 để đạt. Lần làm lại là một lượt kiểm tra mới.
- Điểm tiến độ của phần Mẫu câu trước đây được chia đều giữa Mẫu câu và Ngữ pháp. Hồ sơ cũ đã hoàn tất Mẫu câu giữ nguyên phần trăm và XP. Có thể học lại Ngữ pháp trong mục lục.
- Hai vai ưu tiên các giọng khác nhau theo giọng Anh hoặc Mỹ đã chọn. Khi thiết bị thiếu giọng cùng vùng hoặc không có thông tin giới tính, cặp giọng có thể cùng giới hoặc cùng giọng. Xem [hướng dẫn Android](android/README.md).
- Chọn **Tiếp tục** để chuyển từ. Sau ba từ, ôn bằng tranh, âm thanh và nghĩa. Từ trả lời sai xuất hiện lại. Mỗi nhóm được cộng 5 XP lần đầu hoàn tất.
- Chạm biểu tượng loa trên cùng để tắt âm tự động. Mở mục lục để chuyển phần hoặc tra nhanh từ đã gặp. Tiến độ lưu trong trình duyệt trên từng thiết bị.
- Khi thêm bài, khai báo tranh trong `lessonPictures` và đặt WebP trong `lessons/`. Giữ đúng thứ tự của `cultureRules` và `cultureLab`. Liên kết từng mẫu câu với `phraseNotes`, `phraseStructure` và `structures`. Bổ sung `quizSupport` theo mã câu hỏi và `earGuide` theo mã bài nghe. Kiểm tra thứ tự tình huống, mẫu câu, bài nghe, vai và câu hỏi sau khi sửa giáo trình.

## Tính năng chính

- **Từ Vựng & Khẩu Hình**: Hiển thị phiên âm quốc tế **IPA** song song **cách đọc mô phỏng tiếng Việt** (`IN HOA` nhấn mạnh, chữ thường đọc lướt, `(âm)` bật/xì nhẹ cuối từ), kèm **hình minh họa SVG tương tác** vị trí đặt lưỡi, hướng di chuyển lưỡi, luồng hơi và dáng môi cho 14 tư thế âm chuẩn. Hỗ trợ tra nhanh và tự phân tích bất kỳ từ tiếng Anh nào.
- **Giải nghĩa sâu**: Giải thích nghĩa cốt lõi, cách hiểu bản chất/gốc từ, cụm từ thực chiến hay đi kèm và ví dụ bóc tách nghĩa từng cụm.
- **Chỉnh Phát Âm**: Sửa âm cuối, âm khó không có trong tiếng Việt và trọng âm kèm cặp từ dễ nhầm.
- **Nghe hiểu** bắt đầu với từ khóa, nghĩa, câu mẫu và hướng dẫn nối âm. Tiếp theo người học điền từ, xác định ý chính và học câu đáp.
- **Giao tiếp** có hội thoại mẫu trước khi người học nhập vai trong cuộc họp, lớp học hoặc đời sống.
- **Ôn Tập (SRS)**: Hệ thống thẻ ôn lặp lại ngắt quãng lưu trực tiếp trên trình duyệt mỗi thiết bị (có nút **Sao lưu JSON**).

## Kiểm tra luồng học

Dùng Python với Playwright và Chromium. Chạy `python3 -m http.server 4173 --bind 127.0.0.1` tại thư mục gốc. Trong cửa sổ khác, chạy `python3 tests/teaching.py`. Bài thử dùng hồ sơ trình duyệt mới để kiểm tra thứ tự dạy, gợi ý, luyện lại, lưu vị trí và điều kiện vào bài kiểm tra ở cả hai chủ đề.
