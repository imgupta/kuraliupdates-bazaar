package com.kuraliupdates.bazaar.service;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.*;
/** Conservative parser: only structured rows under a recognizable item table become suggestions. */
@Component
public class SellerInvoiceLineParser {
 private static final Pattern TABLE_HEADER=Pattern.compile("(?i)\\b(item|particulars|description|product)\\b.*\\b(qty|quantity)\\b.*\\b(rate|price)\\b.*\\b(amount|total)\\b");
 private static final Pattern ROW=Pattern.compile("(?i)^(.{2,100}?)\\s+(\\d+(?:\\.\\d{1,3})?)\\s+(?:₹|rs\\.?\\s*)?([\\d,]+(?:\\.\\d{1,2})?)\\s+(?:₹|rs\\.?\\s*)?([\\d,]+(?:\\.\\d{1,2})?)$");
 private static final Pattern EXCLUDED=Pattern.compile("(?i).*(gstin|gst no|vat no|phone|mobile|address|invoice|bill no|subtotal|sub total|grand total|total|tax|cgst|sgst|igst|amount due|balance|thank you|visit again|distributor).*");
 private static final Pattern POS_SIGNAL=Pattern.compile("(?i)\\b(table|covers|waiter|thank you visit again|order token|captain)\\b");
 public ParseResult parse(String text){
  if(text==null||text.isBlank())return new ParseResult("UNKNOWN",List.of());
  String normalized=text.replace('\\u0000',' ').replaceAll("[ \\t]+"," ");
  String lower=normalized.toLowerCase(Locale.ROOT);
  long signals=POS_SIGNAL.matcher(lower).results().count();
  if(signals>=2||(lower.contains("thank you visit again")&&(lower.contains("table")||lower.contains("covers"))))return new ParseResult("SALES_RECEIPT",List.of());
  boolean inTable=false;List<Candidate> candidates=new ArrayList<>();
  for(String raw:normalized.split("\\R")){
   String line=raw.trim().replaceAll("\\s+"," ");if(line.isEmpty())continue;
   if(TABLE_HEADER.matcher(line).find()){inTable=true;continue;}
   if(!inTable)continue;
   if(line.matches("(?i)^(subtotal|sub total|grand total|total|tax|vat|cgst|sgst|igst)\\b.*"))break;
   Matcher row=ROW.matcher(line);if(!row.matches())continue;
   String name=row.group(1).replaceAll("^[0-9]+[.)\\s-]+","").trim();
   if(name.length()<2||EXCLUDED.matcher(name).matches())continue;
   try{
    BigDecimal qty=new BigDecimal(row.group(2)),rate=new BigDecimal(row.group(3).replace(",","")),amount=new BigDecimal(row.group(4).replace(",",""));
    if(qty.signum()<=0||rate.signum()<0||amount.signum()<0)continue;
    if(qty.multiply(rate).subtract(amount).abs().compareTo(new BigDecimal("1.00"))>0)continue;
    candidates.add(new Candidate(name,qty,"piece",rate,new BigDecimal("70")));
   }catch(NumberFormatException ignored){}
  }
  return new ParseResult(candidates.isEmpty()?"UNKNOWN":"PURCHASE_INVOICE",List.copyOf(candidates));
 }
 public record Candidate(String name,BigDecimal quantity,String unit,BigDecimal unitCost,BigDecimal confidence){}
 public record ParseResult(String documentType,List<Candidate> lines){}
}