package dk.digitalidentity.service;

import dk.digitalidentity.dao.ApiClientDao;
import dk.digitalidentity.model.entity.ApiClient;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ApiClientService {
    private final ApiClientDao apiClientDao;

    public ApiClientService(final ApiClientDao apiClientDao) {
        this.apiClientDao = apiClientDao;
    }

    public Optional<ApiClient> getClientByApiKey(final String apiKey) {
        return apiClientDao.findByApiKey(apiKey);
    }

    public Optional<ApiClient> findById(final long id) {
        return apiClientDao.findById(id);
    }

    public List<ApiClient> findAll() {
        return apiClientDao.findAll(Sort.by("name"));
    }

    @Transactional
    public ApiClient create(final String name, final boolean readOnly) {
        return apiClientDao.save(ApiClient.builder()
            .name(name)
            .apiKey(UUID.randomUUID().toString())
            .readOnly(readOnly)
            .build());
    }

    @Transactional
    public void update(final ApiClient client, final String name, final boolean readOnly) {
        client.setName(name);
        client.setReadOnly(readOnly);
        apiClientDao.save(client);
    }

    @Transactional
    public void delete(final ApiClient client) {
        apiClientDao.delete(client);
    }
}
