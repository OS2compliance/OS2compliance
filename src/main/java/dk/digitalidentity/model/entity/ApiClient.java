package dk.digitalidentity.model.entity;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;

@Entity
@Table(name = "api_clients", indexes = @Index(columnList = "apiKey"))
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Audited
public class ApiClient {
    @Id
    @Column
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @Column
    private String name;

    // Kept out of the history, so a key never outlives its client there.
    @Column
    @NotAudited
    private String apiKey;

    @Column
    private String applicationIdentifier;

    @Column
    private boolean readOnly;

    // Rejected by the API, but the fields it maintains stay locked
    @Column
    private boolean blocked;

    @Lob
    @Basic(fetch = FetchType.LAZY)
    @Column
    @NotAudited
    private byte[] icon;

    // Part of the icon's URL, so a new icon is not hidden by the browser's cache; null without an icon
    @Column
    @NotAudited
    private Integer iconVersion;
}
