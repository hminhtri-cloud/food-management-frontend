package vn.foodmanagement.app;
import org.junit.Test;
import static org.junit.Assert.*;
public class FridgeSelectionTest {
  private Ingredient item(String name,String group,double amount){Ingredient i=new Ingredient();i.name=name;i.displayGroup=group;i.quantity=amount;return i;}
  @Test public void clearOnlyIncludesCurrentGroupAndSearch(){
    Ingredient cam=item("Cam sành","FRUIT",3),rau=item("Rau cải","VEGETABLE",2),meat=item("Thịt bò","MEAT",1);
    assertTrue(FridgeSelection.includes(cam,"FRUIT","cam"));assertFalse(FridgeSelection.includes(rau,"FRUIT",""));assertFalse(FridgeSelection.includes(meat,"FRUIT",""));
    assertFalse(FridgeSelection.includes(cam,"FRUIT","bưởi"));assertTrue(FridgeSelection.includes(meat,"ALL","thit bo"));
    cam.quantity=0d;assertFalse(FridgeSelection.includes(cam,"ALL",""));
  }
  @Test public void omittedClassificationCanUseCategoryButNeverDifferentGroup(){
    Ingredient i=item("Rau","OTHER",1);i.categoryName="Rau";
    assertTrue(FridgeSelection.includes(i,"VEGETABLE",""));assertFalse(FridgeSelection.includes(i,"FRUIT",""));
    assertEquals("Trái cây",FridgeSelection.label("FRUIT"));
  }
  @Test public void recipesNeverApplyOldRegionState(){
    ScreenModel model=new ScreenModel();model.regionIds.add(123L);model.useDefaultRegion=true;
    assertEquals("all",model.regions());assertEquals("ALL",model.cuisine);
  }
}
