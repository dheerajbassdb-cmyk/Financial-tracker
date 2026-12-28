import com.financialtracker.app.BillParser;
import java.util.*;
public class BillParserTest {
 static int pass=0,fail=0;
 static void ck(String n, boolean c, Object extra){ if(c){pass++;System.out.println("PASS "+n);}else{fail++;System.out.println("FAIL "+n+" -> "+extra);} }
 public static void main(String[] a){
  Calendar cal=Calendar.getInstance(); cal.set(2026,11,28,14,0,0); long now=cal.getTimeInMillis();
  BillParser.Detected d;
  d=BillParser.parse("com.dreamplug.androidapp","CRED","Your Axis Bank credit card bill of ₹2,450 is due on 14 March 2027. Pay now to avoid late fees.",now);
  ck("CRED Axis", d!=null&&d.kind.equals("bill_due")&&d.amount==2450&&d.dueDate.equals("2027-03-14")&&d.issuer.contains("Axis"), d==null?null:d.issuer+" "+d.amount+" "+d.dueDate);
  d=BillParser.parse("com.bobcard","BOBCARD","Total due Rs. 7,899.50. Due date 18 Apr 2027.",now);
  ck("BOBCARD", d!=null&&d.amount==7899.50&&d.dueDate.equals("2027-04-18"), d==null?null:d.amount+" "+d.dueDate);
  d=BillParser.parse("com.sbicard","SBI Cards","Your SBI Cards bill ₹12,300 due on 21/05/2027",now);
  ck("SBI", d!=null&&d.amount==12300&&d.dueDate.equals("2027-05-21")&&d.issuer.equals("SBI Cards"), d==null?null:d.issuer+" "+d.amount+" "+d.dueDate);
  d=BillParser.parse("com.phonepe.app","PhonePe","Payment successful: ₹2,450 paid to Axis Bank credit card",now);
  ck("payment success", d!=null&&d.kind.equals("payment_success")&&d.amount==2450, d==null?null:d.kind+" "+d.amount);
  d=BillParser.parse("com.axis.mobile","Axis Bank","Your OTP is 123456 for payment of ₹2,450. Do not share.",now);
  ck("OTP ignored", d==null, d);
  d=BillParser.parse("com.whatsapp","Friend","My bill due is ₹2,450 on 14 Mar",now);
  ck("chat ignored", d==null, d);
  d=BillParser.parse("com.dreamplug.androidapp","CRED","You earned 500 coins!",now);
  ck("no amount/keyword ignored", d==null, d);
  d=BillParser.parse("com.google.android.apps.nfc.payment","Google Pay","Electricity bill due: ₹1,240 pay by Jan 5",now);
  ck("GPay electricity year infer", d!=null&&d.amount==1240&&d.dueDate.equals("2027-01-05"), d==null?null:d.issuer+" "+d.dueDate);
  System.out.println(pass+" pass, "+fail+" fail"); if(fail>0)System.exit(1);
 }
}
