package com.kuraliupdates.bazaar.service;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
class SellerInvoiceLineParserTest {
 private final SellerInvoiceLineParser parser=new SellerInvoiceLineParser();
 @Test void restaurantPosReceiptIsClassifiedAndProducesNoInventoryLines(){
  String text="""
   TAX INVOICE
   LEISURE RESTO BAR PVT LTD
   SHOP NO-02 WORLD BUILDING
   GST NO-27AA...
   BillNo : 3738 Date : 27-11-2026
   Table : C3 Covers : 1 Waiter : 0 Waiter
   *Liquor*
   Item Qty Rate Amount
   Open Drink 3.0 15000.0 45000.00
   SubTotal : 45000.00
   VAT 10.00 % 4500.00
   Total : 49500.00
   THANK YOU VISIT AGAIN !
   """;
  var result=parser.parse(text);assertEquals("SALES_RECEIPT",result.documentType());assertTrue(result.lines().isEmpty());
 }
 @Test void supplierInvoiceExtractsOnlyRowsUnderTheItemTable(){
  String text="""
   TAX INVOICE
   ABC WHOLESALE DISTRIBUTORS
   GSTIN 03ABCDE1234F1Z5
   Phone 9876543210
   Invoice No 1234
   Item Qty Rate Amount
   Rice 2 50.00 100.00
   Wheat Flour 5 40.00 200.00
   Subtotal 400.00
   CGST 9% 36.00
   Grand Total 436.00
   """;
  var result=parser.parse(text);assertEquals("PURCHASE_INVOICE",result.documentType());assertEquals(2,result.lines().size());assertEquals("Wheat Flour",result.lines().get(1).name());assertEquals(new BigDecimal("5"),result.lines().get(1).quantity());
 }
}