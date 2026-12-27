package com.einnahme.tracker;
import java.nio.file.*;
public class VecTest {
  static String f(String j,String k){ int i=j.indexOf("\""+k+"\":"); i=j.indexOf(':',i)+1; if(j.charAt(i)=='"'){ int e=i+1; StringBuilder sb=new StringBuilder(); while(j.charAt(e)!='"'){ if(j.charAt(e)=='\\'){e++;} sb.append(j.charAt(e)); e++; } return sb.toString(); } int e=i; while(Character.isDigit(j.charAt(e))) e++; return j.substring(i,e); }
  public static void main(String[] a) throws Exception {
    String j=new String(Files.readAllBytes(Paths.get(a[0])),"UTF-8");
    String pw=f(j,"pw"), salt=f(j,"salt"), iv=f(j,"iv"), text=f(j,"text"); int iter=Integer.parseInt(f(j,"iter"));
    String kdf=Crypto.kdf(pw,salt,iter), ct=Crypto.seal(pw,salt,iv,iter,text);
    System.out.println("kdf  "+(kdf.equals(f(j,"kdf"))?"gleich":"VERSCHIEDEN"));
    System.out.println("seal "+(ct.equals(f(j,"ct"))?"gleich":"VERSCHIEDEN"));
    System.out.println("open "+(Crypto.open(pw,salt,iv,iter,f(j,"ct")).equals(text)?"gleich":"VERSCHIEDEN"));
    try{ Crypto.open(pw+"0",salt,iv,iter,f(j,"ct")); System.out.println("falsches Passwort NICHT erkannt"); }catch(Crypto.BadPassword e){ System.out.println("falsches Passwort erkannt"); }
  }
}
