package com.example.gestionTorneos.controller;

import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.example.gestionTorneos.entity.Usuario;
import com.example.gestionTorneos.service.EstadisticaServ;

import jakarta.servlet.http.HttpSession;

@Controller 
@RequestMapping("/estadisticas")
public class EstadisticaCtrl {

    private final EstadisticaServ estadisticaServ;

    public EstadisticaCtrl(EstadisticaServ estadisticaServ){

        this.estadisticaServ = estadisticaServ;

    }

    //Recupera el usuario de la sesion actual
    private Usuario obtenerUsuarioSesion(HttpSession sesion){

        return (Usuario) sesion.getAttribute("usuarioSesion");

    }

    //Muestra las estadisitcas globales y ranking historico
    @GetMapping 
    public String verEstadisticasGlobales(HttpSession sesion, Model modelo) {

        Usuario usuario = obtenerUsuarioSesion(sesion);

        if (usuario == null) {
            return "redirect:/iniciar-sesion";
        }

        String rol = (String) sesion.getAttribute("rolUsuario");
        Map<String, Object> globalStats = estadisticaServ.calcularEstadisticasGlobales();

        modelo.addAttribute("usuario", usuario);
        modelo.addAttribute("rol", rol);
        modelo.addAttribute("totalTorneos", globalStats.get("totalTorneos"));
        modelo.addAttribute("torneosEnCurso", globalStats.get("torneosEnCurso"));
        modelo.addAttribute("torneosFinalizados", globalStats.get("torneosFinalizados"));
        modelo.addAttribute("totalPartidasFinalizadas", globalStats.get("totalPartidasFinalizadas"));
        modelo.addAttribute("rankingGlobal", globalStats.get("rankingGlobal"));

        return "estadisticas";

    }
    
}
