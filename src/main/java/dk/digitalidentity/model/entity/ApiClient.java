package dk.digitalidentity.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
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

    // Lets the client name the user it acts for in the On-Behalf-Of header, so changes are recorded as theirs.
    @Column
    private boolean onBehalfOf;
}
