package fabio.dev.url_shortener.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public record ActualizarUsuarioSolicitud(
        @Email(message = "El email no es válido")
        @Size(max = 255, message = "El email no puede superar los 255 caracteres")
        String email,

        @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
        String password
) {
}
