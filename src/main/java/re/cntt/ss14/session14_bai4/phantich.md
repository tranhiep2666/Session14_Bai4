Input
user_id
product_id
quantity
checkout_time
payment_status (SUCCESS / FAILED / TIMEOUT)
Output mong đợi
Khi checkout:
    Tạo reservation (giữ hàng) trong 15 phút
Khi thanh toán thành công:
    Trừ kho vĩnh viễn
Khi timeout/hủy:
    Hoàn kho chính xác (không mất, không dư)

giải pháp:
Không giữ transaction lâu. Thay vào đó:
Khi checkout:
    Trừ tồn kho ngay (soft reserve)
    Tạo order với status = PENDING
    Ghi expired_at = now + 15 phút
Khi thanh toán:
    Nếu trong thời gian → chuyển CONFIRMED
    Nếu quá hạn → reject

so sánh:
Order Pending:
    - Ưu điểm: Đơn giản, dễ hiểu
    - Nhược điểm: Dễ bị lỗi nếu có nhiều đơn hàng, khó quản lý tồn kho chính xác
Reservation:
    - Ưu điểm: Quản lý tồn kho chính xác, giảm rủi ro lỗi
    - Nhược điểm: Phức tạp hơn, cần xử lý timeout và hoàn kho đúng cách