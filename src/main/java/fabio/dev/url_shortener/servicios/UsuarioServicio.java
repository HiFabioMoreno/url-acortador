package fabio.dev.url_shortener.servicios;

import fabio.dev.url_shortener.dtos.UsuarioRespuesta;
import fabio.dev.url_shortener.modelos.Usuario;
import fabio.dev.url_shortener.repositorios.UrlRepositorio;
import fabio.dev.url_shortener.repositorios.UsuarioRepositorio;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsuarioServicio {

    private Logger log = LoggerFactory.getLogger(UsuarioServicio.class);
    private final UsuarioRepositorio usuarioRepositorio;
    private final UrlRepositorio urlRepositorio;
    private final PasswordEncoder passwordEncoder;

    public UsuarioServicio(UsuarioRepositorio usuarioRepositorio, UrlRepositorio urlRepositorio, PasswordEncoder passwordEncoder) {
        this.usuarioRepositorio = usuarioRepositorio;
        this.urlRepositorio = urlRepositorio;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UsuarioRespuesta registrarUsuario(String email, String password) {

        log.info("Iniciando registro de usuario");

        if (usuarioRepositorio.existsByEmail(email)) {
            throw new IllegalArgumentException("El email ya existe");
        }

        Usuario usuario = new Usuario();
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode(password));
        usuario.setRole("ROLE_USER");
        usuario.setEnabled(true);

        Usuario guardado = usuarioRepositorio.save(usuario);

        log.info("Usuario registrado com sucesso");

        return new UsuarioRespuesta(
                guardado.getId(),
                guardado.getEmail(),
                guardado.getRole(),
                guardado.getEnabled()
        );
    }

    public Usuario comprobarUsuario(String email) {
        log.info("Iniciando comprobar de usuario");

        return usuarioRepositorio.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));
    }

    @Transactional
    public void eliminarUsuario(Long id, String email) {

        log.info("Eliminando usuario con email: {}", email);

        Usuario usuario = comprobarUsuario(email);

        if (!usuario.getId().equals(id)) {
            throw new EntityNotFoundException("Usuario no encontrado");
        }

        urlRepositorio.deleteByUsuario_Id(id);
        usuarioRepositorio.deleteById(id);

        log.info("Usuario eliminado exitosamente");
    }

}
