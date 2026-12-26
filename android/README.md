# TeaEnglish cho Android

Bản cài cá nhân sử dụng Android WebView và hỗ trợ Android 12 trở lên. Ứng dụng mở bài học, ảnh WebP và mẫu MP3 ngay từ APK. Giọng đọc và nhận diện giọng nói tùy thuộc vào dịch vụ trên điện thoại. Chỉ hỏi quyền micro khi người học bắt đầu thu. Android có thể gửi âm thanh đến nhà cung cấp dịch vụ nhận diện. Chế độ chỉ thu dùng bản ghi tạm trên máy để nghe lại.

WebView lưu tiến độ bằng `speakroot_vn_profile_v1` tại nguồn riêng `https://appassets.androidplatform.net`. Trình duyệt và ứng dụng có dữ liệu riêng. Giữ nguyên tên gói `online.mintea.teaenglish`, nguồn WebView, khóa dữ liệu và chứng chỉ ký khi nâng cấp. Gỡ app hoặc xóa dữ liệu ứng dụng sẽ xóa tiến độ.

## Cập nhật ứng dụng

Mở **Cài đặt → Kiểm tra cập nhật** hoặc chờ lời nhắc lúc mở TeaEnglish. Ứng dụng cũng tự kiểm tra khi trở lại sau ít nhất 30 phút kể từ lần kiểm tra trước. Nếu chưa tiện, chọn **Để sau** để hoãn lời nhắc 24 giờ. Bạn vẫn có thể kiểm tra thủ công.

- Bản 1.0 và 1.1 mở liên kết tải từ [GitHub Releases](https://github.com/minhtyumt-netizen/speakroot-english/releases). Mở tệp đã tải và chọn **Cập nhật**.
- Từ 1.2, nhấn **Cập nhật** để tải trong ứng dụng. TeaEnglish kiểm tra kênh đã ký, kích thước, SHA-256, tên gói, phiên bản và chứng chỉ trước khi mở trình cài đặt Android. Android có thể hỏi quyền cài ứng dụng từ nguồn TeaEnglish. Người dùng luôn xác nhận trước khi cài.
- Nếu chỉ có thay đổi bài học, ứng dụng tải các tệp thay đổi và mở lại trang chủ. Ứng dụng giữ bản hiện tại khi tải lỗi hoặc kiểm tra không thành công.
- Không cần gỡ ứng dụng. Bản phát hành công khai chỉ chứa mã, tài nguyên và nội dung học. Dữ liệu cá nhân lưu trên thiết bị.

## Tạo bản cài

Cần Bash, Python 3 với `cryptography`, JDK 17, zip, Android SDK Platform 35 và Build Tools 35.0.0. Đặt `ANDROID_HOME` trỏ tới SDK. Có thể đặt `PLATFORM_JAR`, `BUILD_TOOLS` hoặc `ECJ` nếu dùng đường dẫn riêng hoặc trình biên dịch Eclipse.

Đặt biến môi trường `TEA_KEY` trỏ đến tệp PKCS#12 có bí danh `teaenglish` và `TEA_PASS` trỏ đến tệp mật khẩu một dòng. Cả hai phải ở ngoài kho mã. Sao lưu riêng từng tệp và giữ bí mật. Không đăng khóa hoặc mật khẩu. Chỉ chia sẻ APK đã ký qua GitHub Releases.

## Phát hành

Thực hiện từ thư mục `android`. Kiểm tra nhánh `main`, tăng `revision` so với `tea-release.json` và kiểm thử thay đổi. Chỉ cập nhật trang web sẽ chưa tạo bản phát hành cho app.

### Bài học và giao diện web

Chạy ví dụ `python3 release.py 4 1.2.1 "Bổ sung bài luyện nghe"` khi số bản trước là 3. Lệnh giữ đường dẫn, phiên bản, kích thước và SHA-256 của APK gần nhất để điện thoại chưa nâng cấp vẫn nhận được bản cài. Đẩy `tea-release.json` cùng nội dung mới lên main.

### Ứng dụng Android

1. Tăng `versionCode` và `versionName` trong AndroidManifest.xml. Ví dụ khi nâng từ 1.2.0 lên 1.3.0 và bản nội dung trước là 3, chạy `python3 release.py 4 1.3.0 "Mô tả thay đổi" --build-apk`. Thêm `--min-build` nếu nội dung cần phiên bản Android của TeaEnglish mới hơn.
2. Lệnh tạo APK chứa danh sách nội dung đã ký rồi ký kênh công khai kèm tên và mã kiểm tra của APK hoàn chỉnh. Đặt thư mục Build Tools trong PATH và chạy `python3 ../tests/update_package.py build/TeaEnglish-v1.3.0.apk`. Dùng đúng tệp có phiên bản trong tên, không đóng gói lại sau khi ký kênh.
3. Commit mã nguồn và `tea-release.json`. Tạo và đẩy tag của commit đó, ví dụ `v1.3.0`. Phát hành tệp APK lên GitHub Releases cùng tag. Không đưa tệp cài vào lịch sử Git.
4. Tải lại theo `apkLink` và kiểm tra bằng cùng bài thử. Sau khi xác minh, đẩy commit lên main và kiểm tra [kênh cập nhật](https://teaenglish.mintea.online/tea-release.json) sau khi GitHub Pages triển khai. Không thay nội dung tệp của một phiên bản đã phát hành.
