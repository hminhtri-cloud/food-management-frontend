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
            selected=false; // Explicit selection, even for a confident AI suggestion.
            if(value.quantity!=null)quantity=Validation.number(value.quantity);
            if(value.unit!=null)unit=value.unit;
        }
    }
    public final List<Draft> drafts=new ArrayList<>();
    public long scanHandled=-1, importHandled=-1;
    public boolean reading, submitted;
    public String importKey=UUID.randomUUID().toString(), importBody, cameraUri;
}
