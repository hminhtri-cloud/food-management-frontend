package vn.foodmanagement.app.core.util;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class Formats {
    private Formats() {}
    public static String date(String value){if(value==null)return"Không có";try{return LocalDate.parse(value).format(DateTimeFormatter.ofPattern("dd/MM/yyyy",Locale.ROOT));}catch(Exception error){return value;}}
    public static String moment(String value){if(value==null)return"Chưa ghi nhận";try{return OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm · dd/MM/yyyy",Locale.ROOT));}catch(Exception error){return value;}}
}
