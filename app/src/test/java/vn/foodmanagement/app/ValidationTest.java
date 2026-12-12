package vn.foodmanagement.app;

import org.junit.Test;
import static org.junit.Assert.*;

public class ValidationTest {
    @Test public void decimalQuantityDoesNotStripDecimalPoint(){assertEquals(0.5,Validation.quantity("0.50",false),0);assertEquals(1.25,Validation.quantity("1,25",false),0);assertEquals("0.5",Validation.number(0.50));}
    @Test public void rejectsNegativeOverPrecisionAndOverflows(){for(String value:new String[]{"-1","0.001","NaN","Infinity","100000000","1 bó"})assertThrows(IllegalArgumentException.class,()->Validation.quantity(value,false));}
    @Test public void zeroAllowedOnlyWhenRequested(){assertEquals(0,Validation.quantity("0",true),0);assertThrows(IllegalArgumentException.class,()->Validation.quantity("0",false));}
    @Test public void passwordsAreNotTrimmed(){assertEquals(" secret ",Validation.password(" secret "));assertThrows(IllegalArgumentException.class,()->Validation.password("12345"));assertThrows(IllegalArgumentException.class,()->Validation.password("ấ".repeat(30)));}
    @Test public void datesAreStrictCalendarDates(){assertEquals("2028-02-29",Validation.date("2028-02-29",false));assertNull(Validation.date("",true));for(String value:new String[]{"2026-02-30","2026-2-1","30/11/2026","0000-01-01"})assertThrows(IllegalArgumentException.class,()->Validation.date(value,false));}
    @Test public void acceptsEmailAndPreservesPhoneLeadingZero(){assertEquals("0901234567",Validation.identifier("0901234567"));assertEquals("+84901234567",Validation.identifier(" +84901234567 "));assertEquals("user@example.com",Validation.identifier("user@example.com"));assertThrows(IllegalArgumentException.class,()->Validation.identifier("09abc"));}
    @Test public void registrationDoesNotReportPhoneErrorForMalformedEmail(){
        IllegalArgumentException error=assertThrows(IllegalArgumentException.class,()->Validation.email("testcase001yopmail.com"));
        assertTrue(error.getMessage().startsWith("Email"));
        assertEquals("0987654321",Validation.phone("0987654321"));
        assertThrows(IllegalArgumentException.class,()->Validation.email("0987654321"));
        assertThrows(IllegalArgumentException.class,()->Validation.phone("a@example.com"));
    }
    @Test public void boundedIntegersForServingsAndDays(){assertEquals(100,Validation.integer("100",1,100,"Phần"));assertThrows(IllegalArgumentException.class,()->Validation.integer("1.5",1,100,"Phần"));assertThrows(IllegalArgumentException.class,()->Validation.integer("101",1,100,"Phần"));}
    @Test public void displayDatesKeepCalendarDateAndHandleAbsentValues(){assertEquals("05/12/2026",Formats.date("2026-12-05"));assertEquals("Không có",Formats.date(null));assertEquals("Chưa ghi nhận",Formats.moment(null));}
}
