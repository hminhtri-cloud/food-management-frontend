package vn.foodmanagement.app;

/** Same predicate for rendering and destructive selection: hidden rows are never cleared. */
public final class FridgeSelection {
  private FridgeSelection(){}
  static String normalized(String value){return java.text.Normalizer.normalize(value==null?"":value,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+","").replace('đ','d').replace('Đ','D').toLowerCase(java.util.Locale.ROOT);}
  public static String group(Ingredient i){
    if(i.displayGroup!=null&&!"OTHER".equals(i.displayGroup))return i.displayGroup;
    String c=normalized(i.categoryName);
    if(c.contains("trai cay"))return "FRUIT";if(c.equals("rau"))return "VEGETABLE";
    if(c.contains("hai san"))return "SEAFOOD";if(c.equals("thit"))return "MEAT";
    if(c.contains("sua")||c.equals("trung"))return "DAIRY";
    if(c.contains("gia vi")||c.contains("tinh bot")||c.contains("hat"))return "STAPLE";
    return "OTHER";
  }
  public static boolean includes(Ingredient i,String selected,String query){
    return i.quantity!=null&&i.quantity>0&&("ALL".equals(selected)||selected.equals(group(i)))&&normalized(i.name).contains(normalized(query));
  }
  public static String label(String group){
    switch(group){case "FRUIT":return "Trái cây";case "VEGETABLE":return "Rau củ";case "MEAT":return "Thịt";case "SEAFOOD":return "Hải sản";case "DAIRY":return "Trứng, sữa";case "STAPLE":return "Đồ khô, gia vị";case "OTHER":return "Khác";default:return "Tất cả";}
  }
}
