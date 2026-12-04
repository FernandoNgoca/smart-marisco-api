package mz.com.sgp.controllers;

import java.time.LocalDate;
import java.util.List;
import java.security.Principal;
import org.springframework.web.bind.annotation.RequestHeader;
import mz.com.sgp.services.SaleOperationService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.tags.Tag;
import mz.com.sgp.data.dto.SaleDTO;
import mz.com.sgp.data.dto.SaleRequestDTO;
import mz.com.sgp.data.dto.SaleSummaryDTO;
import mz.com.sgp.data.dto.SalesByDayDTO;
import mz.com.sgp.model.SaleStatus;
import mz.com.sgp.services.SaleServices;


@RestController
@RequestMapping("api/sale/v1")
@Tag(name = "Sale", description = "Endpoints for Managing Sale")
public class SaleController {
    @Autowired private mz.com.sgp.services.OrderLifecycleService orders;
    @Autowired private mz.com.sgp.services.SaleReceiptService receipts;
    @GetMapping("/{id}/receipt")
    public mz.com.sgp.services.SaleReceiptService.Receipt receipt(@org.springframework.web.bind.annotation.PathVariable Long id) { return receipts.receipt(id); }
    public record OrderVersion(Long version) { }
    /** Concluir um pedido é quando o cliente paga, por isso leva a forma de pagamento. */
    public record CompleteOrder(Long version, mz.com.sgp.model.PaymentMethod paymentMethod, String paymentReference,
            java.math.BigDecimal amountReceived) { }

    @GetMapping("/orders/{id}")
    public SaleRequestDTO order(@org.springframework.web.bind.annotation.PathVariable Long id) { return orders.detail(id); }

    @org.springframework.web.bind.annotation.PutMapping("/orders/{id}")
    public SaleDTO updateOrder(@org.springframework.web.bind.annotation.PathVariable Long id, @RequestBody SaleRequestDTO request) {
        return orders.update(id, request);
    }
    @PostMapping("/orders/{id}/complete")
    public SaleDTO completeOrder(@org.springframework.web.bind.annotation.PathVariable Long id, @RequestBody CompleteOrder request) {
        return orders.complete(id, request.version(),
            new mz.com.sgp.data.dto.PaymentDTO(request.paymentMethod(), request.paymentReference(), request.amountReceived()));
    }
    @PostMapping("/orders/{id}/cancel")
    public SaleDTO cancelOrder(@org.springframework.web.bind.annotation.PathVariable Long id, @RequestBody OrderVersion request) {
        return orders.cancel(id, request.version());
    }


	@Autowired
	private SaleServices saleServices;

	@Autowired
	private SaleOperationService saleOperations;

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public SaleDTO create(@RequestBody SaleRequestDTO saleRequestDTO,
            @RequestHeader("Idempotency-Key") String operationKey, Principal principal) {
		return saleOperations.create(principal.getName(), operationKey, saleRequestDTO);
	}

	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<PagedModel<EntityModel<SaleDTO>>> findAll(
			@RequestParam(value = "page", defaultValue = "0") Integer page,
			@RequestParam(value = "size", defaultValue = "12") Integer size,
			@RequestParam(value = "direction", defaultValue = "asc") String direction,
			@RequestParam(value = "sortField", defaultValue = "") String sortField,
			@RequestParam(value = "search", required = false) String search,
			@RequestParam(value = "saleStatus", required = false) SaleStatus saleStatus,
			@RequestParam(value = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(value = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		var sortDirection = "desc".equalsIgnoreCase(direction) ? Sort.Direction.DESC : Sort.Direction.ASC;

		Pageable pageable = PageRequest.of(page, size, Sort.by(sortDirection, saleSortField(sortField)));

		return ResponseEntity.ok(saleServices.history(pageable, false, search, saleStatus, from, to));
	}

	@GetMapping(value = "/history/summary", produces = MediaType.APPLICATION_JSON_VALUE)
	public SaleSummaryDTO historySummary(
			@RequestParam(value = "orders", defaultValue = "false") boolean orders,
			@RequestParam(value = "search", required = false) String search,
			@RequestParam(value = "saleStatus", required = false) SaleStatus saleStatus,
			@RequestParam(value = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(value = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		return saleServices.historySummary(orders, search, saleStatus, from, to);
	}

	@GetMapping(value = "/countByCreatedDate", produces = MediaType.APPLICATION_JSON_VALUE)
	public Long countByCreatedDateBetweenAndSaleStatusAndStatus() {
		return saleServices.countByCreatedDateBetweenAndSaleStatusAndStatus();
	}
	
	@GetMapping(value = "/countYesterdaySales", produces = MediaType.APPLICATION_JSON_VALUE)
	public Long countYesterdaySales() {
		return saleServices.countYesterdaySales();
	}

	@GetMapping(value = "/countSalesCurrentMonth", produces = MediaType.APPLICATION_JSON_VALUE)
	public Long countSalesCurrentMonth() {
		return saleServices.countSalesCurrentMonth();
	}
	
	@GetMapping(value = "/countSalesPreviousMonth", produces = MediaType.APPLICATION_JSON_VALUE)
	public Long countSalesPreviousMonth() {
		return saleServices.countSalesPreviousMonth();
	}
	
	@GetMapping(value ="/find-sales-by-week", produces = MediaType.APPLICATION_JSON_VALUE)
	public List<SalesByDayDTO> getSalesByWeek() {
	    return saleServices.findSalesByWeek();
	}
	
	@GetMapping(value = "/countSalesCurrentDay", produces = MediaType.APPLICATION_JSON_VALUE)
	public Long countSalesCurrentDay() {
		return saleServices.countSalesCurrentDay();
	}
	
	@GetMapping(value = "/countOrdersCurrentDay", produces = MediaType.APPLICATION_JSON_VALUE)
	public Long countOrdersCurrentDay() {
		return saleServices.countOrdersCurrentDay();
	}
	
	@GetMapping(value = "/findAllOrders",produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<PagedModel<EntityModel<SaleDTO>>> findAllOrders(
			@RequestParam(value = "page", defaultValue = "0") Integer page,
			@RequestParam(value = "size", defaultValue = "12") Integer size,
			@RequestParam(value = "direction", defaultValue = "asc") String direction,
			@RequestParam(value = "sortField", defaultValue = "") String sortField,
			@RequestParam(value = "search", required = false) String search,
			@RequestParam(value = "saleStatus", required = false) SaleStatus saleStatus,
			@RequestParam(value = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(value = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		var sortDirection = "desc".equalsIgnoreCase(direction) ? Sort.Direction.DESC : Sort.Direction.ASC;

		Pageable pageable = PageRequest.of(page, size, Sort.by(sortDirection, saleSortField(sortField)));

		return ResponseEntity.ok(saleServices.history(pageable, true, search, saleStatus, from, to));
	}
	
	@GetMapping("/countByStatusAndSaleStatus")
	public long countByStatusAndSaleStatus() {
		return saleServices.countByStatusAndSaleStatus();
	}
    private String saleSortField(String field) {
        return switch (field) {
            case "name", "firstName", "client.firstName" -> "client.firstName";
            case "lastName", "client.lastName" -> "client.lastName";
            case "phoneNumber", "client.phoneNumber" -> "client.phoneNumber";
            case "date", "createdDate" -> "createdDate";
            case "totalValue", "saleStatus", "id" -> field;
            default -> "id";
        };
    }
}
