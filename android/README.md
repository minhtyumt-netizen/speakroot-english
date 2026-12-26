# TeaEnglish cho Android

Bản cài cá nhân sử dụng Android WebView và hỗ trợ Android 12 trở lên. Ứng dụng mở bài học, ảnh WebP và mẫu MP3 ngay từ APK. Giọng đọc và nhận diện giọng nói tùy thuộc vào dịch vụ trên điện thoại. Chỉ hỏi quyền micro khi người học bắt đầu thu. Android có thể gửi âm thanh đến nhà cung cấp dịch vụ nhận diện. Chế độ chỉ thu dùng bản ghi tạm trên máy để nghe lại.

WebView lưu tiến độ bằng `speakroot_vn_profile_v1` tại nguồn riêng `https://appassets.androidplatform.net`. Trình duyệt và ứng dụng có dữ liệu riêng. Giữ nguyên tên gói `online.mintea.teaenglish`, nguồn WebView, khóa dữ liệu và chứng chỉ ký khi nâng cấp. Gỡ app hoặc xóa dữ liệu ứng dụng sẽ xóa tiến độ.

## TeaEnglish 1.1.0

Bản nội dung số 2 dùng được cả trên APK 1.0.0 và 1.1.0. Kênh công khai giữ `apkBuild=1` vì không phân phối APK cá nhân ở đó. Cài đè APK 1.1.0 cùng chữ ký để dùng tính năng hai giọng. Ứng dụng ưu tiên hai giọng có sẵn trên máy theo vùng đã chọn. Tính năng này tùy thuộc vào bộ đọc của Android.

## Tạo bản cài

Cần Bash, Python 3 với `cryptography`, JDK 17, zip, Android SDK Platform 35 và Build Tools 35.0.0. Đặt `ANDROID_HOME` trỏ tới SDK. Có thể đặt `PLATFORM_JAR`, `BUILD_TOOLS` hoặc `ECJ` nếu dùng đường dẫn riêng hoặc trình biên dịch Eclipse.

Đặt biến môi trường `TEA_KEY` trỏ đến tệp PKCS#12 có bí danh `teaenglish` và `TEA_PASS` trỏ đến tệp mật khẩu một dòng. Cả hai phải ở ngoài kho mã. Sao lưu riêng từng tệp và giữ bí mật. Không đăng khóa, mật khẩu hoặc APK cá nhân lên GitHub Pages.

Từ thư mục `android`, chạy `bash build.sh`. Lệnh kiểm tra nội dung đã ký, đóng gói các tệp trong danh sách, ký và xác minh `build/TeaEnglish.apk`. Cài bản mới cùng chữ ký trực tiếp lên bản cũ.

## Phát hành bản cập nhật

1. Kiểm tra nhánh `main` và đọc số `revision` bên trong `payload` của `tea-release.json`. Kiểm thử cả web và ứng dụng sau khi sửa.
2. Với bài học, hình, âm thanh, giao diện hoặc JavaScript mới, tăng `revision` và phiên bản nội dung. Ví dụ cho lần cập nhật tiếp theo `python3 release.py 3 1.1.1 "Bổ sung bài luyện nghe"`. Khi thêm kiểu tệp mới, kiểm tra cả danh sách cho phép trong `LessonStore.java` và quy tắc trong `release.py`.
3. Với thay đổi mã Java, quyền hoặc tài nguyên Android, tăng `versionCode` và đổi `versionName` trong manifest, rồi tạo kênh với `--apk-build` tương ứng. Đặt `--min-build` bằng `versionCode` thấp nhất của app chạy được nội dung mới. Chỉ đặt `--apk-link` khi đã có đường dẫn HTTPS tin cậy trên tên miền TeaEnglish hoặc mục Releases của dự án được phép chia sẻ. Nếu không có liên kết, gửi APK đã ký riêng cho người dùng. Tạo lại APK và thử cài đè.
4. Đưa `tea-release.json` cùng các tệp thực tế của bản phát hành lên nhánh `main`. Xác minh [kênh cập nhật](https://teaenglish.mintea.online/tea-release.json) sau khi Pages triển khai. Chỉ thay đổi trang web sẽ chưa cập nhật ứng dụng đã cài.
5. Mở **Cài đặt → Kiểm tra cập nhật**. Ứng dụng cũng kiểm tra lúc mở mới và khi quay lại sau 6 giờ. Chọn **Để sau** để hoãn lời nhắc 24 giờ. Khi người dùng đồng ý, ứng dụng tải các tệp đã thay đổi và chỉ chuyển phiên bản sau khi kiểm tra chữ ký và nội dung. Android yêu cầu người dùng xác nhận khi cài bản APK mới.
