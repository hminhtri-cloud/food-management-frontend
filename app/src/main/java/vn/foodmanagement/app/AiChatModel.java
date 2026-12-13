package vn.foodmanagement.app;

import java.util.ArrayList;
import java.util.List;

public final class AiChatModel extends RequestModel {
    public static final class Message {
        public String role,content;
        Message(String role,String content){this.role=role;this.content=content;}
    }
    public final List<Message> history=new ArrayList<>();
    public String draft="",pending;
    public boolean consented;
    public boolean loaded;
    public long handled=-1;
}
