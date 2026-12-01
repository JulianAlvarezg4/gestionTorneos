package com.example.gestionTorneos.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.gestionTorneos.entity.Rol;
import com.example.gestionTorneos.entity.Usuario;
import com.example.gestionTorneos.repository.RolRepository;
import com.example.gestionTorneos.repository.UsuarioRepository;

@Service 
public class UsuarioServ {

    private final UsuarioRepository usuarioRepo;
    private final RolRepository rolRepo;
    private final BCryptPasswordEncoder codificadorContra;

    public UsuarioServ(UsuarioRepository usuarioRepo, RolRepository rolRepo){
        this.usuarioRepo = usuarioRepo;
        this.rolRepo = rolRepo;
        this.codificadorContra = new BCryptPasswordEncoder();
    }

    public Usuario obtenerUsuarioPorId(Long idUsuario){
        return usuarioRepo.findById(idUsuario).orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));
    }

    public Usuario registrarJugador(Usuario user){
        if (usuarioRepo.existsByNombreUsuario(user.getNombreUsuario())) {
            throw new IllegalArgumentException("El nombre de usuario ya esta en uso");
        }

        if (usuarioRepo.existsByCorreo(user.getCorreo())) {
            throw new IllegalArgumentException("El correo electronico ya esta registrado");
        }

        Rol rolJugador = rolRepo.findByNombreRol("JUGADOR").orElseThrow(() -> new IllegalStateException("El rol JUGADOR no existe en la base de datos."));

        user.setContrasena(codificadorContra.encode(user.getContrasena()));
        user.setRol(rolJugador);
        user.setEstado(true);
        user.setFechaRegistro(LocalDateTime.now());
        user.setRolSolicitado(null);

        return usuarioRepo.save(user);
    }

    public Usuario autenticarUsuario(String correo, String contrasenaPlana){
        Optional<Usuario> usuarioEncontrado = usuarioRepo.findByCorreo(correo);

        if (usuarioEncontrado.isEmpty()) {
            throw new IllegalArgumentException("Correo o Contraseña incorrectos");
        }

        Usuario usuario = usuarioEncontrado.get();

        if (Boolean.FALSE.equals(usuario.getEstado())) {
            throw new IllegalArgumentException("La cuenta de usuario se encuentra inactiva");
        }

        if (!codificadorContra.matches(contrasenaPlana, usuario.getContrasena())) {
            throw new IllegalArgumentException("Correo o Contraseña incorrectos");
        }

        return usuario;
    }

    @Transactional
    public Usuario solicitarCambioRol(Long idUsuario, String rolSolicitado){

        Usuario usuario = obtenerUsuarioPorId(idUsuario);

        if (!"JUGADOR".equalsIgnoreCase(usuario.getRol().getNombreRol())) {
            throw new IllegalArgumentException("Solo los usuarios con rol JUGADOR pueden solicitar un cambio de rol");
        }

        if (rolSolicitado == null || (!"ADMINISTRADOR".equalsIgnoreCase(rolSolicitado.trim()) && !"ÁRBITRO".equalsIgnoreCase(rolSolicitado.trim()) && !"ARBITRO".equalsIgnoreCase(rolSolicitado.trim()))) {
            throw new IllegalArgumentException("El rol solicitado no es valido");
        }

        String rolNormalizado = "ADMINISTRADOR".equalsIgnoreCase(rolSolicitado.trim()) ? "ADMINISTRADOR" : "ÁRBITRO";
        usuario.setRolSolicitado(rolNormalizado);

        return usuarioRepo.save(usuario);

    }

    public List<Usuario> listarSolicitudesRol(){
        return usuarioRepo.findByRolSolicitadoIsNotNull();
    }

    @Transactional
    public Usuario procesarSolicitudRol(Long idUsuarioObjetivo, String decision, Usuario adminActual){
        
        if (adminActual == null || !"ADMINISTRADOR".equalsIgnoreCase(adminActual.getRol().getNombreRol())) {
            throw new IllegalArgumentException("No tienes permisos para aprobar o rechazar solicitudes de rol");
        }

        Usuario usuarioObjetivo = obtenerUsuarioPorId(idUsuarioObjetivo);

        if (usuarioObjetivo.getRolSolicitado() == null || usuarioObjetivo.getRolSolicitado().trim().isEmpty()) {
            throw new IllegalArgumentException("Este usuario no tiene ninguna solicitud de rol pendiente");
        }

        if ("APROBAR".equalsIgnoreCase(decision)) {
            
            String solicitado = usuarioObjetivo.getRolSolicitado();
            Rol nuevoRol;

            if ("ADMINISTRADOR".equalsIgnoreCase(solicitado)) {
                nuevoRol = rolRepo.findByNombreRol("ADMINISTRADOR").orElseThrow(() -> new IllegalStateException("El rol ADMINISTRADOR no existe en la base de datos"));
            } else {
                nuevoRol = rolRepo.findByNombreRol("ÁRBITRO").or(() -> rolRepo.findByNombreRol("ARBITRO")).orElseThrow(() -> new IllegalStateException("El rol ÁRBITRO no existe en la base de datos"));
            }

            usuarioObjetivo.setRol(nuevoRol);
            usuarioObjetivo.setRolSolicitado(null);

        } else if ("RECHAZAR".equalsIgnoreCase(decision)) {
            usuarioObjetivo.setRolSolicitado(null);
        } else {
            throw new IllegalArgumentException("Accion no valida");
        }

        return usuarioRepo.save(usuarioObjetivo);
        
    }
    
}