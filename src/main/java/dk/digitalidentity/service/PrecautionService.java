package dk.digitalidentity.service;

import dk.digitalidentity.dao.PrecautionDao;
import dk.digitalidentity.model.entity.Precaution;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class PrecautionService {

    @Autowired
    private PrecautionDao precautionDao;
	@Autowired
	private RelationService relationService;

	public List<Precaution> findAll() {
        return precautionDao.findByDeletedFalse();
    }

    public Optional<Precaution> get(final long id) {
        return precautionDao.findById(id);
    }

    public Precaution save(Precaution precaution) {
        return precautionDao.save(precaution);
    }

    public void delete(Precaution precaution) {
		relationService.deleteRelatedTo(precaution.getId());
        precautionDao.delete(precaution);
    }

	public List<Precaution> findByIds(List<Long> ids) {
		return precautionDao.findAllById(ids);
	}

	public Page<Precaution> getPaged(final int pageSize, final int page) {
		return precautionDao.findAll(PageRequest.of(page, pageSize, Sort.by("id")));
	}
}
