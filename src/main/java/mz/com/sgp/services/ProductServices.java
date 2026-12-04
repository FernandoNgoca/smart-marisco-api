package mz.com.sgp.services;

import mz.com.sgp.validation.QuantityRules;

import static mz.com.sgp.mapper.ObjectMapper.parseListObjects;
import static mz.com.sgp.mapper.ObjectMapper.parseObject;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.PagedModel;
import org.springframework.hateoas.server.mvc.WebMvcLinkBuilder;
import org.springframework.stereotype.Service;

import jakarta.transaction.Transactional;
import mz.com.sgp.config.audit.entity.EntityState;
import mz.com.sgp.controllers.ProductController;
import mz.com.sgp.data.dto.ProductDTO;
import mz.com.sgp.exception.ResourceNotFoundException;
import mz.com.sgp.model.ProductEntity;
import mz.com.sgp.repository.ProductRepository;
import mz.com.sgp.repository.StockRepository;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class ProductServices {

	private Logger logger = LoggerFactory.getLogger(ProductServices.class.getName());

	@Autowired
	private ProductRepository productRepository;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private AuditService audit;

	@Autowired
	PagedResourcesAssembler<ProductDTO> assembler;

    public java.util.List<ProductDTO> orderProducts() {
        return parseListObjects(productRepository.findByStatus(EntityState.ACTIVE), ProductDTO.class);
    }

	public PagedModel<EntityModel<ProductDTO>> findAll(Pageable pageable, String search) {

		Page<ProductEntity> product;

		if (search != null && !search.isBlank()) {
			product = productRepository.search(search.toLowerCase(), EntityState.ACTIVE, pageable);
		} else {
			product = productRepository.findAll(pageable, EntityState.ACTIVE);
		}

		return buildPagedModel(pageable, product, search);
	}

	public ProductDTO findById(Long id) {
		logger.info("Procurando produto pelo ID!");

		var entity = productRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Não foi encontrado nenhum produto!"));

		var dto = parseObject(entity, ProductDTO.class);
		// addHateoasLinks(dto);
		return dto;
	}

	public ProductDTO create(ProductDTO product) {

		logger.info("Criando produto!");
		if (product.getMinStock() != null) QuantityRules.stock(product.getMinStock());

		var entity = parseObject(product, ProductEntity.class);

		ProductEntity productEntity = productRepository.findFirstByOrderByIdDesc();

		int code = 0;

		if (productEntity == null) {
			code = 1;
		} else {
			code = (int) (productEntity.getId() + 1);
		}

		entity.setCode(generateCode(code));

		entity = productRepository.save(entity);

		var dto = parseObject(entity, ProductDTO.class);

		return dto;
	}

	public ProductDTO update(ProductDTO product) {

		logger.info("Atualizando o produto!");
		ProductEntity entity = productRepository.findById(product.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Não encontrado prodotp!"));

		// Guarda o histórico de preços: compra e venda, antes → depois.
		var changes = new java.util.ArrayList<String>();
		if (!sameAmount(entity.getPrice(), product.getPrice()))
			changes.add("compra " + AuditService.money(entity.getPrice()) + " → " + AuditService.money(product.getPrice()));
		if (!sameAmount(entity.getSalePrice(), product.getSalePrice()))
			changes.add("venda " + AuditService.money(entity.getSalePrice()) + " → " + AuditService.money(product.getSalePrice()));
		if (!changes.isEmpty())
			audit.record(mz.com.sgp.model.AuditAction.PRODUCT_PRICE, "PRODUCT", entity.getId(), entity.getName() + ": " + String.join("; ", changes));

		entity.setName(product.getName());
		entity.setDescription(product.getDescription());
		entity.setSpeciesId(product.getSpeciesId());
		entity.setPrice(product.getPrice());
		entity.setSalePrice(product.getSalePrice());
		entity.setImage(product.getImage());
		if (product.getMinStock() != null) QuantityRules.stock(product.getMinStock());
		entity.setMinStock(product.getMinStock());

		return parseObject(productRepository.save(entity), ProductDTO.class);
	}

	private static boolean sameAmount(java.math.BigDecimal a, java.math.BigDecimal b) {
		return a == null ? b == null : b != null && a.compareTo(b) == 0;
	}

	@Transactional
	public ProductDTO disableProduct(Long id) {
        var entity = productRepository.lockById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Nenhum registo de produto encontrado!"));
        var stock = stockRepository.lockAllByProductId(id);
        if (stock.stream().anyMatch(item -> item.getQuantity() != null && item.getQuantity().signum() != 0)) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Não é possível apagar este produto porque ainda tem stock. O saldo deve ser zero.");
        }

		entity.setStatus(EntityState.INACTIVE);
        audit.record(mz.com.sgp.model.AuditAction.PRODUCT_DISABLED, "PRODUCT", id, "Produto " + entity.getName() + " desativado");

		productRepository.save(entity);

		var dto = parseObject(entity, ProductDTO.class);
		// addHateoasLinks(dto);
		return dto;
	}

	public long countProducts() {
		return productRepository.countByStatus(EntityState.ACTIVE);
	}

	public String generateCode(int id) {
		return String.format("PROD-%04d", id);
	}

	private PagedModel<EntityModel<ProductDTO>> buildPagedModel(Pageable pageable, Page<ProductEntity> productEntity,
			String search) {

		var ids = productEntity.map(ProductEntity::getId).toList();
		var withStock = ids.isEmpty() ? Set.<Long>of() : new HashSet<>(stockRepository.findProductIdsWithStock(ids));

		var products = productEntity.map(p -> {
			var dto = parseObject(p, ProductDTO.class);
			dto.setHasStock(withStock.contains(p.getId()));
			return dto;
		});

		// Extrair sort corretamente
		String sortField = pageable.getSort().stream().findFirst().map(order -> order.getProperty()).orElse("name");

		String direction = pageable.getSort().stream().findFirst()
				.map(order -> order.getDirection().name().toLowerCase()).orElse("asc");

		Link findAllLink = WebMvcLinkBuilder.linkTo(WebMvcLinkBuilder.methodOn(ProductController.class)
				.findAll(pageable.getPageNumber(), pageable.getPageSize(), direction, sortField, search)).withSelfRel();

		return assembler.toModel(products, findAllLink);
	}
	
	public List<ProductDTO> findProductsWithoutStock() {
		logger.info("Procurar todos os produtos que não estão em estoque.");

		var products = this.productRepository.findProductsWithoutStock(EntityState.ACTIVE);

		return parseListObjects(products, ProductDTO.class);
	}
	
	public List<ProductDTO> findAvailableProducts() {
		logger.info("Procurar todos Produtos com com estoque.");

		var products = this.productRepository.findAvailableProducts(EntityState.ACTIVE);
		var dtos = parseListObjects(products, ProductDTO.class);
		var ids = products.stream().map(ProductEntity::getId).toList();
		if (!ids.isEmpty()) {
			Map<Long, BigDecimal> quantities = new HashMap<>();
			for (Object[] row : stockRepository.sumQuantityByProductId(ids, EntityState.ACTIVE)) {
				quantities.put((Long) row[0], (BigDecimal) row[1]);
			}
			dtos.forEach(dto -> dto.setStockQuantity(quantities.getOrDefault(dto.getId(), BigDecimal.ZERO)));
		}
		return dtos;
	}	
}
