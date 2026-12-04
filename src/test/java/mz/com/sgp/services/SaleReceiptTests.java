package mz.com.sgp.services;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
class SaleReceiptTests {
 @Test void receiptUsesSavedPricesAndRejectsPendingSales(){
  var jdbc=new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:"+java.util.UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1","sa",""));
  jdbc.execute("CREATE TABLE SALE(ID BIGINT,CLIENT_ID BIGINT,STATUS INT,SALE_STATUS VARCHAR,CREATED_DATE TIMESTAMP,COMPLETED_DATE TIMESTAMP,CREATED_BY VARCHAR,TOTAL_VALUE DECIMAL(12,2),PAYMENT_METHOD VARCHAR,PAYMENT_REFERENCE VARCHAR,AMOUNT_RECEIVED DECIMAL(19,2),CHANGE_GIVEN DECIMAL(19,2),SUBTOTAL_VALUE DECIMAL(19,2),DISCOUNT_AMOUNT DECIMAL(19,2),DISCOUNT_REASON VARCHAR)");
  jdbc.execute("CREATE TABLE CLIENT(ID BIGINT,FIRST_NAME VARCHAR,LAST_NAME VARCHAR)");
  jdbc.execute("CREATE TABLE PRODUCT(ID BIGINT,NAME VARCHAR,UNIT_ID BIGINT,SALE_PRICE DECIMAL(12,2))");
  jdbc.execute("CREATE TABLE UNIT(ID BIGINT,SYMBOL VARCHAR)");
  jdbc.execute("CREATE TABLE PAYMENT_METHOD(CODE VARCHAR,NAME VARCHAR)");jdbc.update("INSERT INTO PAYMENT_METHOD VALUES('CASH','Numerário')");
  jdbc.execute("CREATE TABLE SALE_ITEM(ID BIGINT,SALE_ID BIGINT,PRODUCT_ID BIGINT,STATUS INT,QUANTITY DECIMAL(10,3),UNIT_PRICE DECIMAL(12,2))");
  jdbc.update("INSERT INTO SALE VALUES(1,NULL,1,'COMPLETED','2026-10-02 10:00:00',NULL,'seller',15,'CASH',NULL,20,5,NULL,NULL,NULL),(2,NULL,1,'ORDERS','2026-10-02 10:00:00',NULL,'seller',15,NULL,NULL,NULL,NULL,NULL,NULL,NULL),(3,NULL,1,'COMPLETED','2026-10-02 10:00:00',NULL,'seller',20,NULL,NULL,NULL,NULL,NULL,NULL,NULL)");
  jdbc.update("INSERT INTO UNIT VALUES(1,'kg')");jdbc.update("INSERT INTO PRODUCT VALUES(1,'Camarão',1,999)");
  jdbc.update("INSERT INTO SALE_ITEM VALUES(1,1,1,1,1.5,10),(2,3,1,1,2,NULL),(3,4,1,1,2,10)");
  jdbc.update("INSERT INTO SALE VALUES(4,NULL,1,'COMPLETED','2026-10-02 10:00:00',NULL,'manager',18,'CASH',NULL,20,2,20,2,'Cliente habitual')");
  var service=new SaleReceiptService(jdbc);var receipt=service.receipt(1L);
  check(receipt.client().equals("Consumidor final"));check(receipt.total().intValueExact()==15);
  check(receipt.items().get(0).unitPrice().intValueExact()==10 && receipt.items().get(0).subtotal().intValueExact()==15);
  check(receipt.roundingAdjustment().signum()==0);
  check(receipt.payment().label().equals("Numerário") && receipt.payment().amountReceived().intValueExact()==20 && receipt.payment().change().intValueExact()==5);
  check(service.receipt(3L).items().get(0).unitPrice()==null);
  var discounted=service.receipt(4L);
  check(discounted.discount()!=null && discounted.discount().amount().intValueExact()==2 && discounted.discount().reason().equals("Cliente habitual"));
  check(discounted.roundingAdjustment().signum()==0 && discounted.total().intValueExact()==18);
  check(receipt.discount()==null);
  check(service.receipt(3L).payment().method()==null && service.receipt(3L).payment().label().equals("Não registado"));
  try{service.receipt(2L);throw new AssertionError();}catch(org.springframework.web.server.ResponseStatusException e){check(e.getStatusCode().value()==409);}
  try{service.receipt(99L);throw new AssertionError();}catch(org.springframework.web.server.ResponseStatusException e){check(e.getStatusCode().value()==404);}
 }
 private void check(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args){new SaleReceiptTests().receiptUsesSavedPricesAndRejectsPendingSales();System.out.println("Receipt checks passed: saved prices, totals, consumer sale, legacy prices, pending/missing sale.");}
}
