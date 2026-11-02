package dk.digitalidentity.model.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "task_links")
@Getter
@Setter
@NoArgsConstructor
public class TaskLink extends AbstractLink {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private boolean documentGenerated;

	@JsonIgnore
	@ManyToOne
	@JoinColumn(name = "task_id", nullable = false)
	private Task task;

	public TaskLink(final Long id, final String url, final String name, final boolean documentGenerated, final Task task) {
		this.id = id;
		setUrl(url);
		setName(name);
		this.documentGenerated = documentGenerated;
		this.task = task;
	}

	public TaskLink(final Long id, final String url, final Task task) {
		this(id, url, null, false, task);
	}

	public TaskLink(final Long id, final String url, final String name, final Task task) {
		this(id, url, name, false, task);
	}
}
