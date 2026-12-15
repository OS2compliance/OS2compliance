package dk.digitalidentity.service;

import dk.digitalidentity.dao.ApiClientDao;
import dk.digitalidentity.model.entity.ApiClient;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ApiClientService {
    public static final int MAX_ICON_BYTES = 256 * 1024;
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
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
    public ApiClient create(final String name, final boolean readOnly, final byte[] icon) {
        final ApiClient client = ApiClient.builder()
            .name(name)
            .apiKey(UUID.randomUUID().toString())
            .readOnly(readOnly)
            .build();
        if (icon != null) {
            setIcon(client, icon);
        }
        return apiClientDao.save(client);
    }

    /** icon: null keeps the current one. */
    @Transactional
    public void update(final ApiClient client, final String name, final boolean readOnly, final boolean blocked, final byte[] icon) {
        client.setName(name);
        client.setReadOnly(readOnly);
        client.setBlocked(blocked);
        if (icon != null) {
            setIcon(client, icon);
        }
        apiClientDao.save(client);
    }

    /** Replaces the key on the same client, so the fields it maintains stay locked. */
    @Transactional
    public String renew(final ApiClient client) {
        client.setApiKey(UUID.randomUUID().toString());
        apiClientDao.save(client);
        return client.getApiKey();
    }

    @Transactional
    public void delete(final ApiClient client) {
        apiClientDao.delete(client);
    }

    @Transactional(readOnly = true)
    public Optional<byte[]> icon(final long id) {
        return apiClientDao.findById(id).map(ApiClient::getIcon);
    }

    public static String iconPath(final ApiClient client) {
        return client.getIconVersion() == null ? null : "/apiclients/" + client.getId() + "/icon?v=" + client.getIconVersion();
    }

    /** Read from the file's signature, as its name and stated type can be anything. */
    public static Optional<MediaType> iconType(final byte[] icon) {
        if (startsWith(icon, PNG_SIGNATURE)) {
            return Optional.of(MediaType.IMAGE_PNG);
        }
        if (startsWith(icon, JPEG_SIGNATURE)) {
            return Optional.of(MediaType.IMAGE_JPEG);
        }
        return Optional.empty();
    }

    public static boolean isValidIcon(final byte[] icon) {
        return icon.length <= MAX_ICON_BYTES && iconType(icon).isPresent();
    }

    private static void setIcon(final ApiClient client, final byte[] icon) {
        if (!isValidIcon(icon)) {
            throw new IllegalArgumentException("The icon must be a PNG or JPEG of at most " + MAX_ICON_BYTES + " bytes");
        }
        client.setIcon(icon);
        client.setIconVersion(client.getIconVersion() == null ? 1 : client.getIconVersion() + 1);
    }

    private static boolean startsWith(final byte[] bytes, final byte[] prefix) {
        return bytes.length >= prefix.length && Arrays.equals(bytes, 0, prefix.length, prefix, 0, prefix.length);
    }
}
