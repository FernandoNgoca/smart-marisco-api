package mz.com.sgp.services;

import static mz.com.sgp.mapper.ObjectMapper.parseObject;

import java.util.HashMap;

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
import mz.com.sgp.controllers.ClientController;
import mz.com.sgp.data.dto.ClientDTO;
import mz.com.sgp.exception.ResourceNotFoundException;
import mz.com.sgp.model.ClientEntity;
import mz.com.sgp.repository.ClientRepository;
import mz.com.sgp.repository.SaleRepository;
import mz.com.sgp.model.SaleStatus;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ClientServices {

	private Logger logger = LoggerFactory.getLogger(ClientServices.class.getName());

	@Autowired
	ClientRepository clientRepository;

	@Autowired
	SaleRepository saleRepository;

	@Autowired
	AuditService audit;

	@Autowired
	PagedResourcesAssembler<ClientDTO> assembler;

	public PagedModel<EntityModel<ClientDTO>> findAll(Pageable pageable, String search) {

		Page<ClientEntity> product;

		if (search != null && !search.isBlank()) {
			product = clientRepository.search(search.toLowerCase(), EntityState.ACTIVE, pageable);
		} else {
			product = clientRepository.findAll(pageable, EntityState.ACTIVE);
		}

		return buildPagedModel(pageable, product, search);
	}

	public ClientDTO findById(Long id) {
		logger.info("Procurar um cliente com o id: " + id);

		var entity = clientRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Não foi encontrado cliente com o id: " + id));

		var dto = parseObject(entity, ClientDTO.class);
		// addHateoasLinks(dto);
		return dto;
	}

	public ClientDTO create(ClientDTO client) {

		logger.info("Foi criado um cliente: " + client);

		var entity = parseObject(client, ClientEntity.class);

		var dto = parseObject(clientRepository.save(entity), ClientDTO.class);
		// addHateoasLinks(dto);
		return dto;
	}

	public ClientDTO update(ClientDTO customer) {

		logger.info("Atualizando o cliente!");
		ClientEntity entity = clientRepository.findById(customer.getId())
				.orElseThrow(() -> new ResourceNotFoundException("Não encontrado cliente para esse Id!"));

		entity.setFirstName(customer.getFirstName());
		entity.setLastName(customer.getLastName());
		entity.setAddress(customer.getAddress());
		entity.setPhoneNumber(customer.getPhoneNumber());
		entity.setType(customer.getType());
		entity.setEmail(customer.getEmail());

		return parseObject(clientRepository.save(entity), ClientDTO.class);
	}

	@Transactional
	public ClientDTO disableClient(Long id) {
		logger.info("A desativar um cliente!");

		var entity = clientRepository.lockById(id)
				.orElseThrow(() -> new ResourceNotFoundException("Nenhum registo encontrado para este ID!"));
		long pending = saleRepository.countByClientIdAndSaleStatusAndStatus(id, SaleStatus.ORDERS, EntityState.ACTIVE);
		if (pending > 0) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, pending == 1
					? "Não é possível apagar este cliente porque tem 1 pedido pendente. Conclua ou cancele o pedido primeiro."
					: "Não é possível apagar este cliente porque tem " + pending + " pedidos pendentes. Conclua ou cancele os pedidos primeiro.");
		}

		entity.setStatus(EntityState.INACTIVE);
		audit.record(mz.com.sgp.model.AuditAction.CLIENT_DISABLED, "CLIENT", id, "Cliente "
				+ (entity.getFirstName() + " " + (entity.getLastName() == null ? "" : entity.getLastName())).trim() + " desativado");

		clientRepository.save(entity);

		var dto = parseObject(entity, ClientDTO.class);
		// addHateoasLinks(dto);
		return dto;
	}

	public long countClients() {
		return clientRepository.countByStatus(EntityState.ACTIVE);
	}

	private PagedModel<EntityModel<ClientDTO>> buildPagedModel(Pageable pageable, Page<ClientEntity> clientEntity,
			String search) {

		// Pedidos pendentes de todos os clientes da página numa só consulta.
		var ids = clientEntity.map(ClientEntity::getId).toList();
		var pending = new HashMap<Long, Long>();
		if (!ids.isEmpty()) {
			for (Object[] row : saleRepository.countByClientIds(ids, SaleStatus.ORDERS, EntityState.ACTIVE)) {
				pending.put((Long) row[0], ((Number) row[1]).longValue());
			}
		}
		var clients = clientEntity.map(p -> {
			var dto = parseObject(p, ClientDTO.class);
			dto.setPendingOrders(pending.getOrDefault(p.getId(), 0L));
			return dto;
		});

		// Extrair sort corretamente
		String sortField = pageable.getSort().stream().findFirst().map(order -> order.getProperty()).orElse("name");

		String direction = pageable.getSort().stream().findFirst()
				.map(order -> order.getDirection().name().toLowerCase()).orElse("asc");

		Link findAllLink = WebMvcLinkBuilder.linkTo(WebMvcLinkBuilder.methodOn(ClientController.class)
				.findAll(pageable.getPageNumber(), pageable.getPageSize(), direction, sortField, search)).withSelfRel();

		return assembler.toModel(clients, findAllLink);
	}
}
