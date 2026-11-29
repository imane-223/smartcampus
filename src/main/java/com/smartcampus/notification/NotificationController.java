package com.smartcampus.notification;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.smartcampus.auth.security.UtilisateurConnecte;
import com.smartcampus.common.PageResponse;
import com.smartcampus.notification.NotificationService.NotificationResponse;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

	private final NotificationService notifications;

	public NotificationController(NotificationService notifications) {
		this.notifications = notifications;
	}

	@GetMapping
	public PageResponse<NotificationResponse> lister(@AuthenticationPrincipal UtilisateurConnecte utilisateur,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "" + PageResponse.TAILLE_PAR_DEFAUT) int size) {
		return notifications.lister(utilisateur.id(), page, size);
	}

	@PostMapping("/{id}/lecture")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void marquerLue(@PathVariable Long id, @AuthenticationPrincipal UtilisateurConnecte utilisateur) {
		notifications.marquerLue(utilisateur.id(), id);
	}
}
