package com.example.gestionTorneos.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.example.gestionTorneos.dto.PosicionCompetidor;
import com.example.gestionTorneos.entity.Inscripcion;
import com.example.gestionTorneos.entity.Partida;
import com.example.gestionTorneos.entity.Torneo;
import com.example.gestionTorneos.repository.InscripcionRepository;
import com.example.gestionTorneos.repository.PartidaRepository;
import com.example.gestionTorneos.repository.TorneoRepository;

@Service
public class EstadisticaServ {

    private final InscripcionRepository inscripcionRepo;
    private final PartidaRepository partidaRepo;
    private final TorneoRepository torneoRepo;

    public EstadisticaServ(InscripcionRepository inscripcionRepo,PartidaRepository partidaRepo, TorneoRepository torneoRepo) {
        
        this.inscripcionRepo = inscripcionRepo;
        this.partidaRepo = partidaRepo;
        this.torneoRepo = torneoRepo;

    }

    //Formate el noombre visible del competidor, equipo o individual
    private String obtenerNombreCompetidor(Inscripcion inscripcion) {
        
        if (inscripcion == null) {
            return "Por definir";
        }

        if (inscripcion.getEquipo() != null) {
            return "[" + inscripcion.getEquipo().getEtiqueta() + "] " + inscripcion.getEquipo().getNombreEquipo();
        }

        return inscripcion.getUsuario() != null ? inscripcion.getUsuario().getNombreUsuario() : "Participante";
    
    }

    /*
        Calcula la tabla de posiciones y el rendimiento de todos los competidores aprobados en un torneo
        Sistema de puntos = Victoria 3 pts, Empate = 1pt, Derrota 0 pts
    */
    public List<PosicionCompetidor> calcularTablaPosiciones(Torneo torneo) {

        List<Inscripcion> aprobadas = inscripcionRepo.findByTorneoAndEstadoAprobacion(torneo, "APROBADA");
        Map<Long, PosicionCompetidor> mapaPosiciones = new LinkedHashMap<>();

        for (Inscripcion ins : aprobadas) {
            mapaPosiciones.put(ins.getIdInscripcion(), new PosicionCompetidor(ins, obtenerNombreCompetidor(ins)));
        }

        List<Partida> partidas = partidaRepo.findByTorneoOrderByNumeroRondaAsc(torneo);
        Long idCampeonFinal = null;
        int mayorRonda = 0;

        for (Partida p : partidas) {
            
            if (p.getNumeroRonda() != null && p.getNumeroRonda() > mayorRonda) {
                mayorRonda = p.getNumeroRonda();
            }

            Inscripcion local = p.getCompetidorLocal();
            Inscripcion visitante = p.getCompetidorVisitante();

            PosicionCompetidor posLocal = local != null ? mapaPosiciones.get(local.getIdInscripcion()) : null;
            PosicionCompetidor posVisitante = visitante != null ? mapaPosiciones.get(visitante.getIdInscripcion()) : null;

            if (posLocal != null && p.getNumeroRonda() != null && p.getNumeroRonda() > posLocal.getRondaMaxima()) {
                posLocal.setRondaMaxima(p.getNumeroRonda());
            }
            
            if (posVisitante != null && p.getNumeroRonda() != null && p.getNumeroRonda() > posVisitante.getRondaMaxima()) {
                posVisitante.setRondaMaxima(p.getNumeroRonda());
            }

            if (!"FINALIZADA".equalsIgnoreCase(p.getEstadoPartida())) {
                continue;
            }

            int ptsL = p.getPuntajeLocal() != null ? p.getPuntajeLocal() : 0;
            int ptsV = p.getPuntajeVisitante() != null ? p.getPuntajeVisitante() : 0;

            if (posLocal != null) {
                posLocal.setPartidasJugadas(posLocal.getPartidasJugadas() + 1);
                posLocal.setPuntosFavor(posLocal.getPuntosFavor() + ptsL);
                posLocal.setPuntosContra(posLocal.getPuntosContra() + ptsV);
            }

            if (posVisitante != null) {
                posVisitante.setPartidasJugadas(posVisitante.getPartidasJugadas() + 1);
                posVisitante.setPuntosFavor(posVisitante.getPuntosFavor() + ptsV);
                posVisitante.setPuntosContra(posVisitante.getPuntosContra() + ptsL);
            }

            if (p.getGanador() != null) {
                Long idGanador = p.getGanador().getIdInscripcion();

                if (local != null && local.getIdInscripcion().equals(idGanador)) {
                    
                    if (posLocal != null) {
                        posLocal.setVictorias(posLocal.getVictorias() + 1);
                        posLocal.setPuntosTabla(posLocal.getPuntosTabla() + 3);
                    }
                    
                    if (posVisitante != null) {
                        posVisitante.setDerrotas(posVisitante.getDerrotas() + 1);
                    }

                } else if (visitante != null && visitante.getIdInscripcion().equals(idGanador)) {
                    
                    if (posVisitante != null) {
                        posVisitante.setVictorias(posVisitante.getVictorias() + 1);
                        posVisitante.setPuntosTabla(posVisitante.getPuntosTabla() + 3);
                    }

                    if (posLocal != null) {
                        posLocal.setDerrotas(posLocal.getDerrotas() + 1);
                    }

                }

                if (!"LIGA".equalsIgnoreCase(torneo.getFormato()) && "FINALIZADO".equalsIgnoreCase(torneo.getEstado()) && p.getNumeroRonda() != null && p.getNumeroRonda() == mayorRonda) {
                    idCampeonFinal = idGanador;
                }

            } else {

                if (posLocal != null) {
                    posLocal.setEmpates(posLocal.getEmpates() + 1);
                    posLocal.setPuntosTabla(posLocal.getPuntosTabla() + 1);
                }

                if (posVisitante != null) {
                    posVisitante.setEmpates(posVisitante.getEmpates() + 1);
                    posVisitante.setPuntosTabla(posVisitante.getPuntosTabla() + 1);
                }

            }
            
        }

        List<PosicionCompetidor> tabla = new ArrayList<>(mapaPosiciones.values());
        
        for (PosicionCompetidor item : tabla) {
            item.setDiferenciaPuntos(item.getPuntosFavor() - item.getPuntosContra());
        }

        final Long campeonId = idCampeonFinal;

        if ("LIGA".equalsIgnoreCase(torneo.getFormato())) {
            tabla.sort((a, b) -> {
                int cmpPts = Integer.compare(b.getPuntosTabla(), a.getPuntosTabla());
                
                if (cmpPts != 0) {
                    return cmpPts;
                }
                
                int cmpDif = Integer.compare(b.getDiferenciaPuntos(), a.getDiferenciaPuntos());
                
                if (cmpDif != 0) {
                    return cmpDif;
                }

                int cmpFavor = Integer.compare(b.getPuntosFavor(), a.getPuntosFavor());
                
                if (cmpFavor != 0) {
                    return cmpFavor;
                }

                return Integer.compare(b.getVictorias(), a.getVictorias());

            });
        } else {
            tabla.sort((a, b) -> {

                boolean aEsCampeon = campeonId != null && a.getInscripcion().getIdInscripcion().equals(campeonId);
                boolean bEsCampeon = campeonId != null && b.getInscripcion().getIdInscripcion().equals(campeonId);
                
                if (aEsCampeon != bEsCampeon) {
                    return aEsCampeon ? -1 : 1;
                }

                int cmpRonda = Integer.compare(b.getRondaMaxima(), a.getRondaMaxima());

                if (cmpRonda != 0) {
                    return cmpRonda;
                }

                int cmpVic = Integer.compare(b.getVictorias(), a.getVictorias());

                if (cmpVic != 0) {
                    return cmpVic;
                }

                int cmpDif = Integer.compare(b.getDiferenciaPuntos(), a.getDiferenciaPuntos());

                if (cmpDif != 0) {
                    return cmpDif;
                }

                return Integer.compare(b.getPuntosFavor(), a.getPuntosFavor());

            });
            
        }

        for (int i = 0; i < tabla.size(); i++) {
            tabla.get(i).setPuesto(i + 1);
        }

        return tabla;
    }

    //Devueve los 3 primeros lugares para el podio SI ya hay partidas finalizadas en el torneo
    public List<PosicionCompetidor> obtenerPodio(List<PosicionCompetidor> tablaPosiciones) {

        List<PosicionCompetidor> podio = new ArrayList<>();
        boolean hayPartidasJugadas = false;

        for (PosicionCompetidor pos : tablaPosiciones) {
            
            if (pos.getPartidasJugadas() > 0) {
                hayPartidasJugadas = true;
                break;
            }

        }

        if (!hayPartidasJugadas) {
            return podio;
        }

        int limite = Math.min(3, tablaPosiciones.size());

        for (int i = 0; i < limite; i++) {
            podio.add(tablaPosiciones.get(i));
        }

        return podio;

    }

    //Calcula datos de un torneo, partidas jugadas, pendientes, puntos totales y tambien porcentaje del avance
    public Map<String, Object> calcularResumenTorneo(Torneo torneo) {

        List<Partida> partidas = partidaRepo.findByTorneoOrderByNumeroRondaAsc(torneo);
        int totalPartidas = partidas.size();
        int finalizadas = 0;
        int totalPuntos = 0;

        for (Partida p : partidas) {
            
            if ("FINALIZADA".equalsIgnoreCase(p.getEstadoPartida())) {
                finalizadas++;
                totalPuntos += (p.getPuntajeLocal() != null ? p.getPuntajeLocal() : 0);
                totalPuntos += (p.getPuntajeVisitante() != null ? p.getPuntajeVisitante() : 0);
            }

        }

        int pendientes = totalPartidas - finalizadas;
        int porcentajeAvance = totalPartidas > 0 ? Math.round((finalizadas * 100.0f) / totalPartidas) : 0;

        Map<String, Object> resumen = new LinkedHashMap<>();
        
        resumen.put("totalPartidas", totalPartidas);
        resumen.put("partidasFinalizadas", finalizadas);
        resumen.put("partidasPendientes", pendientes);
        resumen.put("totalPuntosAnotados", totalPuntos);
        resumen.put("porcentajeAvance", porcentajeAvance);
        
        return resumen;
    
    }

    //Calcula estadisitcas globales y el ranking acumulado
    public Map<String, Object> calcularEstadisticasGlobales() {

        List<Torneo> todosTorneos = torneoRepo.findAll();
        int totalTorneos = todosTorneos.size();
        int torneosEnCurso = 0;
        int torneosFinalizados = 0;
        int totalPartidasFinalizadas = 0;

        Map<String, PosicionCompetidor> acumuladoGlobal = new LinkedHashMap<>();

        for (Torneo t : todosTorneos) {
            
            if ("EN_CURSO".equalsIgnoreCase(t.getEstado())) {
                torneosEnCurso++;
            } else if ("FINALIZADO".equalsIgnoreCase(t.getEstado())) {
                torneosFinalizados++;
            }

            List<PosicionCompetidor> tablaTorneo = calcularTablaPosiciones(t);
            
            for (PosicionCompetidor pos : tablaTorneo) {
                
                if (pos.getPartidasJugadas() == 0) {
                    continue;
                }
                
                String clave = pos.getNombreParticipante();
                PosicionCompetidor global = acumuladoGlobal.computeIfAbsent(clave, k -> new PosicionCompetidor(pos.getInscripcion(), k));

                global.setPartidasJugadas(global.getPartidasJugadas() + pos.getPartidasJugadas());
                global.setVictorias(global.getVictorias() + pos.getVictorias());
                global.setEmpates(global.getEmpates() + pos.getEmpates());
                global.setDerrotas(global.getDerrotas() + pos.getDerrotas());
                global.setPuntosFavor(global.getPuntosFavor() + pos.getPuntosFavor());
                global.setPuntosContra(global.getPuntosContra() + pos.getPuntosContra());
                global.setDiferenciaPuntos(global.getPuntosFavor() - global.getPuntosContra());
                global.setPuntosTabla(global.getPuntosTabla() + pos.getPuntosTabla());

            }

            for (Partida p : partidaRepo.findByTorneoOrderByNumeroRondaAsc(t)) {
                
                if ("FINALIZADA".equalsIgnoreCase(p.getEstadoPartida())) {
                    totalPartidasFinalizadas++;
                }

            }

        }

        List<PosicionCompetidor> rankingGlobal = new ArrayList<>(acumuladoGlobal.values());
        rankingGlobal.sort((a, b) -> {
            
            int cmpPts = Integer.compare(b.getPuntosTabla(), a.getPuntosTabla());
            
            if (cmpPts != 0) {
                return cmpPts;
            }
            
            int cmpVic = Integer.compare(b.getVictorias(), a.getVictorias());
            
            if (cmpVic != 0) {
                return cmpVic;
            }

            return Integer.compare(b.getDiferenciaPuntos(), a.getDiferenciaPuntos());

        });

        for (int i = 0; i < rankingGlobal.size(); i++) {
            rankingGlobal.get(i).setPuesto(i + 1);
        }

        Map<String, Object> globalStats = new LinkedHashMap<>();

        globalStats.put("totalTorneos", totalTorneos);
        globalStats.put("torneosEnCurso", torneosEnCurso);
        globalStats.put("torneosFinalizados", torneosFinalizados);
        globalStats.put("totalPartidasFinalizadas", totalPartidasFinalizadas);
        globalStats.put("rankingGlobal", rankingGlobal);

        return globalStats;

    }

}