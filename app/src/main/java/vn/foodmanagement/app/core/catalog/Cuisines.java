package vn.foodmanagement.app.core.catalog;

public final class Cuisines {
    private Cuisines() {}
    public static final String VIETNAMESE="VIETNAMESE",INTERNATIONAL="INTERNATIONAL";
    public static String label(String code){return INTERNATIONAL.equals(code)?"Món nước ngoài":"Món Việt";}
}
