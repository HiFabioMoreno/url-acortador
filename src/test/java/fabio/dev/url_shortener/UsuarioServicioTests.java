package fabio.dev.url_shortener;

import fabio.dev.url_shortener.dtos.ActualizarUsuarioSolicitud;
import fabio.dev.url_shortener.dtos.UsuarioPerfilRespuesta;
import fabio.dev.url_shortener.dtos.UsuarioRespuesta;
import fabio.dev.url_shortener.modelos.Usuario;
import fabio.dev.url_shortener.repositorios.UrlRepositorio;
import fabio.dev.url_shortener.repositorios.UsuarioRepositorio;
import fabio.dev.url_shortener.servicios.UsuarioServicio;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UsuarioServicioTests {

    private static final String EMAIL = "registro@gmail.com";
    private static final String PASSWORD = "Test1234!";
    private static final String PASSWORD_ENCODED = "$2a$10$hashGenerado";

    @Mock
    private UsuarioRepositorio usuarioRepositorio;

    @Mock
    private UrlRepositorio urlRepositorio;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UsuarioServicio usuarioServicio;

    @Test
    @DisplayName("Deberia registrar un usuario y retornar un dto sin la entidad ni la contraseña")
    void deberiaRegistrarUsuarioRetornandoDto() {

        when(usuarioRepositorio.existsByEmail(EMAIL)).thenReturn(false);
        when(passwordEncoder.encode(PASSWORD)).thenReturn(PASSWORD_ENCODED);
        when(usuarioRepositorio.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario usuario = invocation.getArgument(0);
            usuario.setId(1L);
            return usuario;
        });

        UsuarioRespuesta respuesta = usuarioServicio.registrarUsuario(EMAIL, PASSWORD);

        assertEquals(1L, respuesta.id());
        assertEquals(EMAIL, respuesta.email());
        assertEquals("ROLE_USER", respuesta.role());
        assertTrue(respuesta.enabled());
        assertEquals(4, UsuarioRespuesta.class.getRecordComponents().length);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepositorio).save(captor.capture());
        Usuario guardado = captor.getValue();
        assertEquals(EMAIL, guardado.getEmail());
        assertEquals(PASSWORD_ENCODED, guardado.getPassword());
        assertEquals("ROLE_USER", guardado.getRole());
        assertTrue(guardado.getEnabled());
        assertNotEquals(PASSWORD, guardado.getPassword());

        verify(passwordEncoder).encode(PASSWORD);
    }

    @Test
    @DisplayName("Deberia obtener el perfil del usuario autenticado como DTO")
    void deberiaObtenerUsuarioActual() {

        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setEmail(EMAIL);
        usuario.setPassword(PASSWORD_ENCODED);
        usuario.setRole("ROLE_USER");
        usuario.setEnabled(true);

        when(usuarioRepositorio.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));

        UsuarioPerfilRespuesta respuesta = usuarioServicio.obtenerUsuarioActual(EMAIL);

        assertEquals(EMAIL, respuesta.email());
        assertEquals(PASSWORD_ENCODED, respuesta.password());
        assertEquals(2, UsuarioPerfilRespuesta.class.getRecordComponents().length);
    }

    @Test
    @DisplayName("No deberia registrar un usuario con un email ya existente")
    void noDeberiaRegistrarUsuarioConEmailDuplicado() {

        when(usuarioRepositorio.existsByEmail(EMAIL)).thenReturn(true);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> usuarioServicio.registrarUsuario(EMAIL, PASSWORD));

        assertEquals("El email ya existe", error.getMessage());
        verify(usuarioRepositorio, never()).save(any(Usuario.class));
        verifyNoInteractions(passwordEncoder);
    }


    @Test
    @DisplayName("Deberia eliminar el usuario propio y sus urls asociadas")
    void deberiaEliminarUsuarioPropioYSusUrls() {

        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setEmail(EMAIL);
        when(usuarioRepositorio.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));

        usuarioServicio.eliminarUsuario(1L, EMAIL);

        InOrder orden = inOrder(urlRepositorio, usuarioRepositorio);
        orden.verify(urlRepositorio).deleteByUsuario_Id(1L);
        orden.verify(usuarioRepositorio).deleteById(1L);
    }

    @Test
    @DisplayName("No deberia permitir eliminar una cuenta que no pertenece al usuario autenticado")
    void noDeberiaEliminarUsuarioDeOtroUsuario() {

        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setEmail(EMAIL);
        when(usuarioRepositorio.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));

        EntityNotFoundException error = assertThrows(EntityNotFoundException.class,
                () -> usuarioServicio.eliminarUsuario(2L, EMAIL));

        assertEquals("Usuario no encontrado", error.getMessage());
        verify(urlRepositorio, never()).deleteByUsuario_Id(anyLong());
        verify(usuarioRepositorio, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("Deberia actualizar email y password del usuario autenticado y retornar DTO")
    void deberiaActualizarUsuarioPropio() {

        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setEmail(EMAIL);
        usuario.setPassword(PASSWORD_ENCODED);
        usuario.setRole("ROLE_USER");
        usuario.setEnabled(true);

        when(usuarioRepositorio.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
        when(usuarioRepositorio.existsByEmail("nuevo@gmail.com")).thenReturn(false);
        when(passwordEncoder.encode("Nueva1234!")).thenReturn("$2a$10$nuevoHash");
        when(usuarioRepositorio.save(any(Usuario.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UsuarioRespuesta respuesta = usuarioServicio.actualizarUsuario(
                1L,
                new ActualizarUsuarioSolicitud("nuevo@gmail.com", "Nueva1234!"),
                EMAIL
        );

        assertEquals(1L, respuesta.id());
        assertEquals("nuevo@gmail.com", respuesta.email());
        assertEquals("ROLE_USER", respuesta.role());
        assertTrue(respuesta.enabled());

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepositorio).save(captor.capture());
        Usuario guardado = captor.getValue();
        assertEquals("nuevo@gmail.com", guardado.getEmail());
        assertEquals("$2a$10$nuevoHash", guardado.getPassword());
        assertNotEquals("Nueva1234!", guardado.getPassword());
    }

    @Test
    @DisplayName("No deberia actualizar usuario si el email ya existe")
    void noDeberiaActualizarUsuarioConEmailDuplicado() {

        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setEmail(EMAIL);
        usuario.setPassword(PASSWORD_ENCODED);
        usuario.setRole("ROLE_USER");
        usuario.setEnabled(true);

        when(usuarioRepositorio.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
        when(usuarioRepositorio.existsByEmail("ocupado@gmail.com")).thenReturn(true);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> usuarioServicio.actualizarUsuario(1L, new ActualizarUsuarioSolicitud("ocupado@gmail.com", null), EMAIL));

        assertEquals("El email ya existe", error.getMessage());
        verify(usuarioRepositorio, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("No deberia actualizar usuario ajeno")
    void noDeberiaActualizarUsuarioAjeno() {

        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setEmail(EMAIL);
        when(usuarioRepositorio.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));

        EntityNotFoundException error = assertThrows(EntityNotFoundException.class,
                () -> usuarioServicio.actualizarUsuario(2L, new ActualizarUsuarioSolicitud("nuevo@gmail.com", null), EMAIL));

        assertEquals("Usuario no encontrado", error.getMessage());
        verify(usuarioRepositorio, never()).save(any(Usuario.class));
    }

    @Test
    @DisplayName("No deberia actualizar usuario sin campos")
    void noDeberiaActualizarUsuarioSinCampos() {

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> usuarioServicio.actualizarUsuario(1L, new ActualizarUsuarioSolicitud(null, null), EMAIL));

        assertEquals("Debe proporcionar al menos un campo para actualizar", error.getMessage());
        verifyNoInteractions(usuarioRepositorio);
        verifyNoInteractions(passwordEncoder);
    }
}
