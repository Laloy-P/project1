package io.github.laloyp.redaction.document;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Web layer: maps upload, Redaction and expiry refusals to error responses with a stable code and a French message. */
@RestControllerAdvice
class UploadRefusalHandler {

    @ExceptionHandler(UploadRefused.class)
    ResponseEntity<ErrorResponse> refused(UploadRefused refusal) {
        return switch (refusal.reason()) {
            case NOT_A_PDF -> error(HttpStatus.UNSUPPORTED_MEDIA_TYPE, refusal,
                    "Ce fichier n'est pas un PDF. Choisissez un document PDF.");
            case FILE_TOO_LARGE -> error(HttpStatus.PAYLOAD_TOO_LARGE, refusal,
                    "Ce fichier dépasse la taille maximale de " + PdfDocuments.MAX_FILE_SIZE_MEGABYTES + " Mo.");
            case PASSWORD_PROTECTED -> error(HttpStatus.UNPROCESSABLE_ENTITY, refusal,
                    "Ce PDF est protégé par un mot de passe. Retirez la protection puis déposez-le à nouveau.");
            case UNREADABLE_PDF -> error(HttpStatus.UNPROCESSABLE_ENTITY, refusal,
                    "Ce PDF est endommagé ou illisible. Vérifiez le fichier ou exportez-le à nouveau en PDF.");
            case SCANNED_PAGE -> error(HttpStatus.UNPROCESSABLE_ENTITY, refusal,
                    "La page " + refusal.pageNumber() + " ne contient presque pas de texte (page scannée ou vide). "
                            + "Les documents scannés ne sont pas encore pris en charge.");
        };
    }

    @ExceptionHandler(AlreadyRedacted.class)
    ResponseEntity<ErrorResponse> alreadyRedacted() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ErrorResponse("ALREADY_REDACTED",
                "Ce document a déjà été caviardé. Déposez-le à nouveau pour recommencer.", null));
    }

    @ExceptionHandler(DocumentExpired.class)
    ResponseEntity<ErrorResponse> documentExpired() {
        return ResponseEntity.status(HttpStatus.GONE).body(new ErrorResponse("DOCUMENT_EXPIRED",
                "Ce document a expiré ou a déjà été téléchargé : déposez-le à nouveau.", null));
    }

    private static ResponseEntity<ErrorResponse> error(HttpStatus status, UploadRefused refusal, String message) {
        return ResponseEntity.status(status)
                .body(new ErrorResponse(refusal.reason().name(), message, refusal.pageNumber()));
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ErrorResponse(String code, String message, Integer pageNumber) {
    }
}
