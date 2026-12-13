package vn.foodmanagement.app;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class AiScanModel extends RequestModel {
    public static final class Draft {
        public RecognitionItem item;
        public boolean selected;
        public String quantity="", unit="", expiry="";
        Draft(RecognitionItem value) {
            item=value;
            selected=value.ingredientId!=null; // Review all matched rows with one explicit final confirmation.
            if(value.quantity!=null)quantity=Validation.number(value.quantity);
            if(value.unit!=null)unit=value.unit;
        }
        public String effectiveUnit(){return !unit.trim().isEmpty()?unit.trim():item.defaultUnit!=null&&!item.defaultUnit.trim().isEmpty()?item.defaultUnit.trim():"g";}
    }
    public final List<Draft> drafts=new ArrayList<>();
    public long scanHandled=-1, importHandled=-1;
    public boolean reading, submitted,cameraStarted;
    public String importKey=UUID.randomUUID().toString(), importBody, cameraUri;
}
