package com.example.gestionTorneos.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.gestionTorneos.entity.Usuario;
import com.example.gestionTorneos.service.UsuarioServ;

import jakarta.servlet.http.HttpSession;

@Controller 
public class AutenticacionCtrl {
    
    private final UsuarioServ usuarioServ;

    public AutenticacionCtrl(UsuarioServ usuarioServ){
        this.usuarioServ = usuarioServ;
    }

    @GetMapping("/")
    public String raiz(HttpSession sesion){
        if (sesion.getAttribute("usuarioSesion") != null) {
            return "redirect:/inicio";
        }

        return "redirect:/iniciar-sesion";

    }

    @GetMapping("/registro")
    public String mostrarRegistro(Model modelo, HttpSession sesion){
        if (sesion.getAttribute("usuarioSesion") != null) {
            return "redirect:/inicio";
        }

        modelo.addAttribute("usuario", new Usuario());
        return "registro";

    }

    @PostMapping("/registro")
    public String procesarRegistro(@ModelAttribute("usuario") Usuario usuario, Model modelo, RedirectAttributes attrRedireccion){
        
        try {
            usuarioServ.registrarJugador(usuario);
            attrRedireccion.addFlashAttribute("mensajeExito", "Registro Exitoso. Ya puedes iniciar sesion");
            return "redirect:/iniciar-sesion";
        } catch (IllegalArgumentException | IllegalStateException e){
            modelo.addAttribute("mensajeError", e.getMessage());
            return "registro";
        }

    }

    @GetMapping("/iniciar-sesion")
    public String mostrarInicioSesion(HttpSession sesion){
        
        if (sesion.getAttribute("usuarioSesion") != null) {
            return "redirect:/inicio";
        }

        return "iniciar-sesion";

    }

    @PostMapping("/iniciar-sesion")
    public String procesarIniciarSesion(@RequestParam("correo") String correo, @RequestParam("contrasena") String contrasena, HttpSession sesion, Model modelo){

        try{
            Usuario usuarioAutenticado = usuarioServ.autenticarUsuario(correo, contrasena);
            sesion.setAttribute("usuarioSesion", usuarioAutenticado);
            sesion.setAttribute("rolUsuario", usuarioAutenticado.getRol().getNombreRol());
            return "redirect:/inicio";
        } catch (IllegalArgumentException e){
            modelo.addAttribute("mensajeError", e.getMessage());
            return "iniciar-sesion";
        }

    }

    @GetMapping("/inicio")
    public String mostrarInicio(HttpSession sesion, Model modelo){
        
        Usuario usuarioSesion = (Usuario) sesion.getAttribute("usuarioSesion");
        
        if (usuarioSesion == null) {
            return "redirect:/iniciar-sesion";
        }

        Usuario usuario = usuarioServ.obtenerUsuarioPorId(usuarioSesion.getIdUsuario());
        String rol = usuario.getRol().getNombreRol();
        sesion.setAttribute("usuarioSesion", usuario);
        sesion.setAttribute("rolUsuario", rol);

        if ("ADMINISTRADOR".equals(rol)) {
            modelo.addAttribute("solicitudesRol", usuarioServ.listarSolicitudesRol());
        }

        modelo.addAttribute("usuario", usuario);
        modelo.addAttribute("rol", rol);

        return "inicio";

    }

    @PostMapping("/solicitar-rol")
    public String solicitarCambioRol(@RequestParam("rolSolicitado") String rolSolicitado, HttpSession sesion, RedirectAttributes attrRedireccion){

        Usuario usuario = (Usuario) sesion.getAttribute("usuarioSesion");
        
        if (usuario == null) {
            return "redirect:/iniciar-sesion";
        }

        try {
            Usuario actualizado = usuarioServ.solicitarCambioRol(usuario.getIdUsuario(), rolSolicitado);
            sesion.setAttribute("usuarioSesion", actualizado);
            attrRedireccion.addFlashAttribute("mensajeExito", "Solicitud enviada para el rol " + actualizado.getRolSolicitado() + ". Un administrador la revisara pronto.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            attrRedireccion.addFlashAttribute("mensajeError", e.getMessage());
        }

        return "redirect:/inicio";

    }

    @PostMapping("/gestion-roles/{idUsuario}")
    public String gestionarSolicitudRol(@PathVariable("idUsuario") Long idUsuario, @RequestParam("decision") String decision, HttpSession sesion, RedirectAttributes attrRedireccion){

        Usuario admin = (Usuario) sesion.getAttribute("usuarioSesion");
        
        if (admin == null) {
            return "redirect:/iniciar-sesion";
        }

        try {
            usuarioServ.procesarSolicitudRol(idUsuario, decision, admin);
            attrRedireccion.addFlashAttribute("mensajeExito", "Solicitud de cambio de rol actualizada correctamente.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            attrRedireccion.addFlashAttribute("mensajeError", e.getMessage());
        }

        return "redirect:/inicio";

    }

    @GetMapping("/cerrar-sesion")
    public String cerrarSesion(HttpSession sesion, RedirectAttributes attrRedireccion){

        sesion.invalidate();
        attrRedireccion.addFlashAttribute("mensajeExito", "Has cerrado sesion correctamente");

        return "redirect:/iniciar-sesion";

    }

}