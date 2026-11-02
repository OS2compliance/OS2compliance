package dk.digitalidentity.service;

import dk.digitalidentity.dao.ThreatAssessmentDao;
import dk.digitalidentity.dao.ThreatAssessmentResponseDao;
import dk.digitalidentity.dao.ThreatCatalogDao;
import dk.digitalidentity.dao.ThreatCatalogThreatDao;
import dk.digitalidentity.dao.grid.ThreatCatalogGridDao;
import dk.digitalidentity.exception.ThreatInUseException;
import dk.digitalidentity.model.entity.ThreatAssessment;
import dk.digitalidentity.model.entity.ThreatCatalog;
import dk.digitalidentity.model.entity.ThreatCatalogThreat;
import dk.digitalidentity.model.entity.grid.ThreatCatalogGrid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static dk.digitalidentity.service.FilterService.buildPageable;
import static dk.digitalidentity.service.FilterService.validateSearchFilters;

@Service
@RequiredArgsConstructor
public class CatalogService {
    private final ThreatCatalogDao threatCatalogDao;
    private final ThreatCatalogThreatDao threatCatalogThreatDao;
    private final ThreatAssessmentResponseDao threatAssessmentResponseDao;
    private final ThreatAssessmentDao threatAssessmentDao;
    private final ThreatCatalogGridDao threatCatalogGridDao;

    public Page<ThreatCatalogGrid> getCatalogs(final String sortColumn, final String sortDirection, final Map<String, String> filters, final int page, final int pageLimit) {
        final String hiddenFilter = filters.get("hidden");
        if (hiddenFilter == null || hiddenFilter.isEmpty()) {
            // Default to only showing visible catalogs
            filters.put("hidden", "false");
        } else if ("ALL".equals(hiddenFilter)) {
            filters.remove("hidden");
        }

        return threatCatalogGridDao.findAllWithColumnSearch(
            validateSearchFilters(filters, ThreatCatalogGrid.class),
            buildPageable(page, pageLimit, sortColumn, sortDirection),
            ThreatCatalogGrid.class
        );
    }

    public List<ThreatCatalog> findAll() {
        return threatCatalogDao.findAll();
    }

    public List<ThreatCatalog> findAllVisible() {
        return threatCatalogDao.findAllByHiddenFalse();
    }

    /**
     * Et skjult katalog skal stadig kunne sendes retur af formularen, ellers fravælger næste gem det - og
     * fravalg sletter besvarelserne.
     */
    public List<ThreatCatalog> findSelectableFor(final ThreatAssessment threatAssessment) {
        final List<ThreatCatalog> selectable = new ArrayList<>(findAllVisible());
        threatAssessment.getThreatCatalogs().stream()
            .filter(attached -> selectable.stream().noneMatch(v -> v.getIdentifier().equals(attached.getIdentifier())))
            .forEach(selectable::add);
        return selectable;
    }

    public Optional<ThreatCatalog> get(final String identifier) {
        return threatCatalogDao.findById(identifier);
    }

    public ThreatCatalog save(final ThreatCatalog threatCatalog) {
        return threatCatalogDao.save(threatCatalog);
    }

    public void delete(final ThreatCatalog threatCatalog) {
        threatCatalogDao.delete(threatCatalog);
    }

    public ThreatCatalogThreat saveThreat(final ThreatCatalogThreat threat) {
        return threatCatalogThreatDao.save(threat);
    }

    public Optional<ThreatCatalogThreat> getThreat(final String identifier) {
        return threatCatalogThreatDao.findById(identifier);
    }

    public boolean threatInUse(final ThreatCatalogThreat threat) {
        return threatAssessmentResponseDao.countByThreatCatalogThreat(threat) > 0;
    }

    public boolean inUse(final ThreatCatalog threatCatalog) {
        return threatAssessmentDao.countByThreatCatalogsContains(threatCatalog) > 0;
    }

	@Transactional
	public ThreatCatalog createCatalog(final String identifier, final String name, final boolean hidden) {
		final ThreatCatalog catalog = new ThreatCatalog();
		catalog.setIdentifier(identifier == null ? UUID.randomUUID().toString() : identifier);
		catalog.setName(name);
		catalog.setHidden(hidden);
		catalog.setThreats(new ArrayList<>());
		return threatCatalogDao.save(catalog);
	}

	@Transactional
	public void updateCatalog(final ThreatCatalog catalog, final String name, final boolean hidden) {
		catalog.setName(name);
		catalog.setHidden(hidden);
		threatCatalogDao.save(catalog);
	}

	/**
	 * A threat of the catalog, so a threat of another catalog cannot be changed through this one.
	 */
	public Optional<ThreatCatalogThreat> getThreat(final ThreatCatalog catalog, final String identifier) {
		return catalog.getThreats().stream()
				.filter(threat -> threat.getIdentifier().equals(identifier))
				.findAny();
	}

	/**
	 * Creates a threat last among the threats of the same type in the catalog. The identifier is generated when it is null.
	 */
	@Transactional
	public ThreatCatalogThreat createThreat(final ThreatCatalog catalog, final String identifier, final String threatType, final String description) {
		final ThreatCatalogThreat threat = new ThreatCatalogThreat();
		threat.setIdentifier(identifier == null ? UUID.randomUUID().toString() : identifier);
		threat.setThreatCatalog(catalog);
		threat.setThreatType(threatType);
		threat.setDescription(description);
		threat.setSortKey(maxSortKeyInType(catalog, threatType) + 1);
		final ThreatCatalogThreat saved = saveThreat(threat);
		catalog.getThreats().add(saved);
		return saved;
	}

	/**
	 * A threat that changes type is placed last among the threats of the new type.
	 */
	@Transactional
	public void updateThreat(final ThreatCatalog catalog, final ThreatCatalogThreat threat, final String threatType, final String description) {
		if (!sameType(threat.getThreatType(), threatType)) {
			threat.setSortKey(maxSortKeyInType(catalog, threatType) + 1);
		}
		threat.setThreatType(threatType);
		threat.setDescription(description);
		saveThreat(threat);
	}

	@Transactional
	public void deleteThreat(final ThreatCatalog catalog, final ThreatCatalogThreat threat) {
		if (threatInUse(threat)) {
			throw new ThreatInUseException(threat.getIdentifier());
		}
		catalog.getThreats().remove(threat);
		deleteThreat(threat);
	}

	/**
	 * Swaps places with the threat above it, or the one below it. Threats are only ordered among threats of the same type,
	 * and nothing happens at the ends.
	 */
	@Transactional
	public void moveThreat(final ThreatCatalog catalog, final ThreatCatalogThreat threat, final boolean down) {
		final Comparator<ThreatCatalogThreat> bySortKey = Comparator.comparingLong(CatalogService::sortKeyOf);
		final List<ThreatCatalogThreat> sameType = catalog.getThreats().stream()
				.filter(other -> sameType(threat.getThreatType(), other.getThreatType()))
				.sorted(down ? bySortKey.reversed() : bySortKey)
				.toList();
		ThreatCatalogThreat previous = null;
		for (final ThreatCatalogThreat current : sameType) {
			if (previous != null && current.getIdentifier().equals(threat.getIdentifier())) {
				final long newKey = sortKeyOf(previous);
				previous.setSortKey(sortKeyOf(current));
				current.setSortKey(newKey);
				break;
			}
			previous = current;
		}
	}

	private static long maxSortKeyInType(final ThreatCatalog catalog, final String threatType) {
		return catalog.getThreats().stream()
				.filter(threat -> sameType(threat.getThreatType(), threatType))
				.mapToLong(CatalogService::sortKeyOf)
				.max()
				.orElse(0L);
	}

	private static boolean sameType(final String first, final String second) {
		return first == null ? second == null : first.equalsIgnoreCase(second);
	}

	private static long sortKeyOf(final ThreatCatalogThreat threat) {
		return threat.getSortKey() == null ? 0L : threat.getSortKey();
	}

    @Transactional
    public void deleteThreat(final ThreatCatalogThreat threat) {
        threatCatalogThreatDao.delete(threat);
    }

    @Transactional
    public void copyToNew(final ThreatCatalog source) {
        final ThreatCatalog catalog = new ThreatCatalog();
        catalog.setIdentifier(UUID.randomUUID().toString());
        catalog.setName(source.getName());
        catalog.setHidden(source.isHidden());
        final ThreatCatalog savedCatalog = threatCatalogDao.save(catalog);
        final List<ThreatCatalogThreat> copiedThreats = threatCatalogThreatDao.findByThreatCatalog(source).stream()
            .map(t -> copyThreatTo(t, savedCatalog))
            .collect(Collectors.toList());
        savedCatalog.setThreats(copiedThreats);
    }

    private ThreatCatalogThreat copyThreatTo(final ThreatCatalogThreat source, final ThreatCatalog destination) {
        final ThreatCatalogThreat threat = new ThreatCatalogThreat();
        threat.setIdentifier(UUID.randomUUID().toString());
        threat.setThreatCatalog(destination);
        threat.setSortKey(source.getSortKey());
        threat.setDescription(source.getDescription());
        threat.setRights(source.isRights());
        threat.setThreatType(source.getThreatType());
        return threatCatalogThreatDao.save(threat);
    }

	public List<ThreatCatalog> findByIdentifierIn(Set<String> catalogIdentifiers) {
		return threatCatalogDao.findByIdentifierIn(catalogIdentifiers);
	}
}
