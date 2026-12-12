package vn.foodmanagement.app;

/** Visible entry points, shared by the directory and navigation contract tests. */
public final class FeatureDirectory {
    private FeatureDirectory() {}
    public static final class Entry {
        public final String title,description,target;
        public final boolean form;
        Entry(String title,String description,String target,boolean form){this.title=title;this.description=description;this.target=target;this.form=form;}
    }
    private static Entry page(String title,String description,String target){return new Entry(title,description,target,false);}
    private static Entry form(String title,String description,String target){return new Entry(title,description,target,true);}
    public static Entry[] entries(boolean admin){
        if(admin)return new Entry[]{page("Thống kê","Tổng quan và món được xem / gợi ý nhiều","adminStats"),page("Công thức","Thêm, sửa, xóa công thức và ảnh","adminRecipes"),page("Nguyên liệu chuẩn","Quản lý tên, nhóm và đơn vị","adminIngredients"),page("Nhóm nguyên liệu","Quản lý danh mục nhóm","adminCategories"),page("Vùng miền","Quản lý vùng ẩm thực","adminRegions"),page("Người dùng","Tìm kiếm, khóa và mở khóa","adminUsers"),page("Kiểm duyệt đánh giá","Ẩn / hiện nhận xét","adminReviews"),page("Tài khoản","Bảo mật, giao diện và đăng xuất","account")};
        return new Entry[]{
            page("Tủ lạnh","Thêm, sửa, lọc, sắp xếp và ghi nhận sử dụng","fridge"),
            page("Món ăn & gợi ý","Tìm món, chọn vùng, kiểm tra nguyên liệu và nấu","recipes"),
            page("Món yêu thích","Các công thức đã lưu","favorites"),
            page("Mua sắm","Đánh dấu đã mua, chuyển nhiều mục vào tủ, chia sẻ","shopping"),
            page("Thực đơn tuần","Lên từng bữa, mở món để nấu, gom nhu cầu mua","plans"),
            page("Nhắc hạn nguyên liệu","Xem lô sắp hết hạn / hết hạn và xử lý","reminders"),
            page("Gia đình & tủ chung","Tạo, tham gia, mời, quản lý thành viên và tủ chung","households"),
            page("Lịch sử nấu","Xem bữa đã nấu và lượng thực tế đã dùng","history"),
            page("Lịch sử sử dụng & bỏ đi","Theo dõi điều chỉnh nguyên liệu","adjustments"),
            page("Thống kê lãng phí","Xem theo ngày, nhóm và đơn vị","waste"),
            page("Scan nguyên liệu","Chụp/chọn ảnh, kiểm tra nguyên liệu rồi thêm vào tủ","recognition"),
            page("Scan hóa đơn","Đọc dòng thực phẩm, xác nhận lượng và hạn dùng","receipt"),
            page("Chat với AI","Tư vấn món ăn và bảo quản theo tủ cá nhân","aiChat"),
            form("Hồ sơ cá nhân","Sửa tên và ảnh đại diện","profile"),
            form("Khẩu vị & dị ứng","Chọn vùng mặc định, nguyên liệu và nhóm kiêng","preferences"),
            form("Cài đặt nhắc hạn","Giờ nhắc, quyền thông báo và đăng ký thiết bị","notifications"),
            form("Xác minh liên hệ","Xác minh email hoặc số điện thoại bằng OTP","verification"),
            page("Thiết bị đăng nhập","Xem và thu hồi phiên","sessions"),
            page("Tài khoản & bảo mật","Đổi liên hệ, mật khẩu, giao diện và đăng xuất","account")};
    }
}
