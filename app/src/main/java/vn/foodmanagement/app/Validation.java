package vn.foodmanagement.app;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;

public final class Validation {
    private Validation() {}
    public static String required(String value, String label) {
        if (value == null || value.trim().isEmpty()) throw new IllegalArgumentException("Vui lòng nhập " + label.toLowerCase(Locale.ROOT));
        return value.trim();
    }
    public static double quantity(String value, boolean allowZero) {
        try {
            BigDecimal number = new BigDecimal(required(value,"số lượng").replace(',','.'));
            if (number.stripTrailingZeros().scale() > 2 || number.signum() < (allowZero ? 0 : 1) || number.compareTo(new BigDecimal("99999999.99")) > 0) throw new NumberFormatException();
            return number.doubleValue();
        } catch (NumberFormatException error) { throw new IllegalArgumentException("Số lượng " + (allowZero?"không âm":"phải lớn hơn 0") + ", tối đa 2 số thập phân"); }
    }
    public static int integer(String value,int min,int max,String label) {
        try { int number = Integer.parseInt(value.trim()); if(number < min || number > max) throw new NumberFormatException(); return number; }
        catch (Exception error) { throw new IllegalArgumentException(label + " từ " + min + " đến " + max); }
    }
    public static String password(String value) {
        if (value == null || value.length()<6 || value.getBytes(StandardCharsets.UTF_8).length>72) throw new IllegalArgumentException("Mật khẩu từ 6 ký tự, tối đa 72 byte");
        return value; // Never trim a password.
    }
    public static String date(String value, boolean nullable) {
        if (nullable && (value==null || value.trim().isEmpty())) return null;
        try { String result = value.trim(); if(!result.matches("\\d{4}-\\d{2}-\\d{2}") || LocalDate.parse(result).getYear()<1) throw new DateTimeParseException("date",result,0); return result; }
        catch(Exception error) { throw new IllegalArgumentException("Ngày cần đúng định dạng YYYY-MM-DD"); }
    }
    public static String identifier(String value) {
        String result = required(value,"email hoặc số điện thoại");
        return result.contains("@") ? email(result) : phone(result);
    }
    public static String email(String value) {
        String result = required(value,"email");
        if(result.length()>255 || !result.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))
            throw new IllegalArgumentException("Email không hợp lệ; cần có @ và tên miền");
        return result;
    }
    public static String phone(String value) {
        String result = required(value,"số điện thoại");
        if(!result.matches("\\+?[0-9]{8,15}"))
            throw new IllegalArgumentException("SĐT cần 8–15 chữ số, có thể bắt đầu bằng +");
        return result;
    }
    public static String number(double value) { return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString(); }
}
