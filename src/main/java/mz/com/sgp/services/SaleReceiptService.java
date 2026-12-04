package mz.com.sgp.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly=true)
public class SaleReceiptService {
    private final JdbcTemplate jdbc;
    public SaleReceiptService(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    public record Item(String product, String unit, BigDecimal quantity, BigDecimal unitPrice, BigDecimal subtotal) {}
    /** Pagamento no recibo; method é null nas vendas anteriores ao registo da forma de pagamento. */
    public record Payment(String method, String label, String reference, BigDecimal amountReceived, BigDecimal change) {}
    /** Desconto do Gerente: subtotal antes dele, valor e motivo; null quando a venda não tem desconto. */
    public record Discount(BigDecimal subtotal, BigDecimal amount, String reason) {}
    public record Receipt(long id, String date, String client, String operator, BigDecimal total, BigDecimal roundingAdjustment, List<Item> items, Payment payment, Discount discount) {}
    public Receipt receipt(Long id) {
        var sales=jdbc.query("SELECT s.ID,COALESCE(s.COMPLETED_DATE,s.CREATED_DATE),CASE WHEN c.ID IS NULL THEN 'Consumidor final' ELSE TRIM(CONCAT(COALESCE(c.FIRST_NAME,''),' ',COALESCE(c.LAST_NAME,''))) END,COALESCE(s.CREATED_BY,'Não registado'),s.TOTAL_VALUE,s.SALE_STATUS,s.PAYMENT_METHOD,s.PAYMENT_REFERENCE,s.AMOUNT_RECEIVED,s.CHANGE_GIVEN,pm.NAME,s.SUBTOTAL_VALUE,s.DISCOUNT_AMOUNT,s.DISCOUNT_REASON FROM SALE s LEFT JOIN CLIENT c ON c.ID=s.CLIENT_ID LEFT JOIN PAYMENT_METHOD pm ON pm.CODE=s.PAYMENT_METHOD WHERE s.ID=? AND s.STATUS=1",(rs,i)->{
            if (!"COMPLETED".equals(rs.getString(6))) throw new ResponseStatusException(HttpStatus.CONFLICT,"O recibo só está disponível para vendas concluídas");
            String method=rs.getString(7);
            String label=rs.getString(11);
            var payment=new Payment(method,method==null?"Não registado":label==null?method:label,rs.getString(8),rs.getBigDecimal(9),rs.getBigDecimal(10));
            var discount=rs.getBigDecimal(13)==null?null:new Discount(rs.getBigDecimal(12),rs.getBigDecimal(13),rs.getString(14));
            return new Receipt(rs.getLong(1),rs.getTimestamp(2).toLocalDateTime().toString(),rs.getString(3).trim(),rs.getString(4),rs.getBigDecimal(5),BigDecimal.ZERO,List.of(),payment,discount);
        },id);
        if(sales.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Venda não encontrada");
        var sale=sales.get(0);
        var items=jdbc.query("SELECT COALESCE(p.NAME,'Produto indisponível'),COALESCE(u.SYMBOL,''),i.QUANTITY,i.UNIT_PRICE FROM SALE_ITEM i LEFT JOIN PRODUCT p ON p.ID=i.PRODUCT_ID LEFT JOIN UNIT u ON u.ID=p.UNIT_ID WHERE i.SALE_ID=? AND i.STATUS=1 ORDER BY i.ID",(rs,i)->{
            var quantity=rs.getBigDecimal(3);var price=rs.getBigDecimal(4);
            return new Item(rs.getString(1),rs.getString(2),quantity,price,price==null?null:quantity.multiply(price).setScale(2,RoundingMode.HALF_UP));
        },id);
        BigDecimal adjustment = items.stream().anyMatch(item -> item.subtotal()==null) ? BigDecimal.ZERO
            // O desconto não é arredondamento: compara-se o subtotal antes do desconto com a soma das linhas.
            : (sale.discount()==null?sale.total():sale.discount().subtotal()).subtract(items.stream().map(Item::subtotal).reduce(BigDecimal.ZERO,BigDecimal::add));
        return new Receipt(sale.id(),sale.date(),sale.client(),sale.operator(),sale.total(),adjustment,items,sale.payment(),sale.discount());
    }
}
