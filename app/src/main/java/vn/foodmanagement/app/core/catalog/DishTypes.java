package vn.foodmanagement.app.core.catalog;

public final class DishTypes {
    private DishTypes() {}
    public static final String[] CODES={"SAVORY","SOUP","VEGETABLE","SALAD","STAPLE","SNACK","DESSERT","DRINK","OTHER"};
    public static final String[] LABELS={"Món mặn","Canh / súp","Rau / món xào rau","Gỏi / salad","Cơm / bún / mì","Ăn nhẹ / khai vị","Tráng miệng","Đồ uống","Món khác"};
    public static String label(String code){for(int i=0;i<CODES.length;i++)if(CODES[i].equals(code))return LABELS[i];return "Món khác";}
    public static String meal(String code){return "BREAKFAST".equals(code)?"Bữa sáng":"LUNCH".equals(code)?"Bữa trưa":"DINNER".equals(code)?"Bữa tối":"Bữa phụ";}
}
