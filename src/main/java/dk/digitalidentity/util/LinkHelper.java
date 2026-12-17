package dk.digitalidentity.util;

import org.springframework.stereotype.Component;

import dk.digitalidentity.model.entity.AbstractLink;

// Bean so templates can call @linkHelper.linkify on links already stored without a safe scheme
@Component
public class LinkHelper {

    public String linkify(final String link) {
        return AbstractLink.withScheme(link);
    }

}
