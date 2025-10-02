package com.digis01.ClienteEscuela.Controller;

import com.digis01.ClienteEscuela.ML.Materia;
import com.digis01.ClienteEscuela.ML.Profesor;
import com.digis01.ClienteEscuela.ML.Result;
import jakarta.validation.Valid;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import static org.codehaus.groovy.runtime.StringGroovyMethods.contains;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.ui.Model;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("profesor")
public class ProfesorController {

    @Autowired
    private RestTemplate restTemplate;

    /* ========================= LISTADO + SEARCH (GET) ========================= */
    @GetMapping
    public String Index(Model model,
            @RequestParam(required = false) String nombre,
            @RequestParam(required = false) String apellidomaterno,
            @RequestParam(required = false) String apellidopaterno,
            @RequestParam(required = false, name = "idMateria") Integer idMateria,
            @RequestParam(required = false) Integer estatus) {

        // 1) Traer TODO desde /profesoresapi/all  -> Result<List<Profesor>> (lista en 'object')
        ResponseEntity<Result<List<Profesor>>> responseEntity = restTemplate.exchange(
                "http://localhost:8080/profesoresapi/all",
                HttpMethod.GET,
                HttpEntity.EMPTY,
                new ParameterizedTypeReference<Result<List<Profesor>>>() {
        }
        );

        List<Profesor> all = Collections.emptyList();
        if (responseEntity.getStatusCode().is2xxSuccessful()
                && responseEntity.getBody() != null
                && responseEntity.getBody().correct
                && responseEntity.getBody().object != null) {
            all = responseEntity.getBody().object;
        }

        // 2) Filtrar en cliente (como tu ejemplo de UsuarioController)
        final int materiaFiltro = (idMateria == null) ? 0 : idMateria;
        final Integer estatusFiltro = estatus;

        List<Profesor> filtrados = all.stream()
                .filter(p -> contains(p.getNombre(), nombre))
                .filter(p -> contains(p.getApellidoPaterno(), apellidopaterno))
                .filter(p -> contains(p.getApellidoMaterno(), apellidomaterno))
                .filter(p -> materiaFiltro == 0 || (p.getMateria() != null && Objects.equals(p.getMateria().getIdmateria(), materiaFiltro)))
                .filter(p -> estatusFiltro == null || Objects.equals(p.getEstatus(), estatusFiltro))
                .collect(Collectors.toList());

        model.addAttribute("profesores", filtrados);

        // 3) Modelo de filtros para recordar valores en el formulario
        Map<String, Object> filtro = new HashMap<>();
        filtro.put("nombre", nullToEmpty(nombre));
        filtro.put("apellidopaterno", nullToEmpty(apellidopaterno));
        filtro.put("apellidomaterno", nullToEmpty(apellidomaterno));
        filtro.put("idMateria", materiaFiltro);
        filtro.put("estatus", estatusFiltro == null ? "" : estatusFiltro);
        model.addAttribute("profesorbusqueda", filtro);

        // 4) Materias para el select (si tienes /materiaapi/All) -> Result<List<Materia>>
        List<Materia> materias = Collections.emptyList();
        try {
            ResponseEntity<Result<List<Materia>>> materiasResp = restTemplate.exchange(
                    "http://localhost:8080/materiaapi/All",
                    HttpMethod.GET,
                    HttpEntity.EMPTY,
                    new ParameterizedTypeReference<Result<List<Materia>>>() {
            }
            );
            if (materiasResp.getStatusCode().is2xxSuccessful()
                    && materiasResp.getBody() != null
                    && materiasResp.getBody().correct
                    && materiasResp.getBody().object != null) {
                materias = materiasResp.getBody().object;
            }
        } catch (Exception ignore) {
        }
        model.addAttribute("materias", materias);

        return "ProfesorIndex";
    }

    /* ===== Helpers de búsqueda (únicos helpers requeridos) ===== */
    private static String nullToEmpty(String s) {
        return (s == null) ? "" : s;
    }

    private static boolean contains(String campo, String criterio) {
        if (criterio == null || criterio.isBlank()) {
            return true;
        }
        return normalize(campo).contains(normalize(criterio));
    }

    private static String normalize(String s) {
        if (s == null) {
            return "";
        }
        String base = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return base.toLowerCase(Locale.ROOT).trim();
    }

    /* ========================= ACTION (0 = ALTA | >0 = EDITAR) ========================= */
    @GetMapping("/action/{idProfesor}")
    public String action(Model model, @PathVariable("idProfesor") int idProfesor) {

        // Materias (opcional, para select)
        List<Materia> materias = Collections.emptyList();
        try {
            var materiasResp = restTemplate.exchange(
                    "http://localhost:8080/materiaapi/All",
                    HttpMethod.GET,
                    HttpEntity.EMPTY,
                    new ParameterizedTypeReference<Result<List<Materia>>>() {
            }
            );
            if (materiasResp.getStatusCode().is2xxSuccessful()
                    && materiasResp.getBody() != null
                    && materiasResp.getBody().correct
                    && materiasResp.getBody().object != null) {
                materias = materiasResp.getBody().object;
            }
        } catch (Exception ignore) {
        }
        model.addAttribute("materias", materias);

        if (idProfesor == 0) {
            Profesor p = new Profesor();
            p.setIdprofesor(0);
            p.setEstatus(1);
            p.setFechaIngreso(LocalDate.now());
            model.addAttribute("Profesor", p);
            return "ProfesorForm";
        } else {
            ResponseEntity<Result<Profesor>> profResp = restTemplate.exchange(
                    "http://localhost:8080/profesoresapi/{id}",
                    HttpMethod.GET,
                    HttpEntity.EMPTY,
                    new ParameterizedTypeReference<Result<Profesor>>() {
            },
                    idProfesor
            );
            if (profResp.getStatusCode().is2xxSuccessful()
                    && profResp.getBody() != null
                    && profResp.getBody().correct
                    && profResp.getBody().object != null) {
                model.addAttribute("Profesor", profResp.getBody().object);
                return "ProfesorForm";
            }
            return "redirect:/profesor";
        }
    }

    /* ========================= POST UNIFICADO (ALTA / EDICIÓN) ========================= */
    @PostMapping("add")
    public String Add(@Valid @ModelAttribute("Profesor") Profesor profesor,
            @RequestParam(required = false, name = "idmateria") Integer idmateria) {

        if (idmateria != null && idmateria > 0) {
            Materia m = new Materia();
            m.setIdmateria(idmateria);
            profesor.setMateria(m);
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Profesor> entity = new HttpEntity<>(profesor, headers);

        if (profesor.getIdprofesor() == 0) {
            // Alta -> POST /profesoresapi/agregar (pasamos idmateria en query si viene)
            String url = UriComponentsBuilder.fromHttpUrl("http://localhost:8080/profesoresapi/agregar")
                    .queryParamIfPresent("idmateria", Optional.ofNullable(idmateria))
                    .toUriString();

            restTemplate.exchange(
                    url,
                    HttpMethod.POST,
                    entity,
                    new ParameterizedTypeReference<Result<Profesor>>() {
            }
            );
        } else {
            // Edición -> PUT /profesoresapi/update/{id}
            restTemplate.exchange(
                    "http://localhost:8080/profesoresapi/update/{id}",
                    HttpMethod.PUT,
                    entity,
                    new ParameterizedTypeReference<Result<Profesor>>() {
            },
                    profesor.getIdprofesor()
            );
        }
        return "redirect:/profesor";
    }

    /* ========================= CAMBIAR ESTATUS ========================= */
//    @GetMapping("estatus")
//    public String SetEstatus(@RequestParam int idProfesor, @RequestParam int estatus) {
//        String url = UriComponentsBuilder
//                .fromHttpUrl("http://localhost:8080/profesoresapi/{id}/estatus")
//                .queryParam("estatus", estatus)
//                .buildAndExpand(idProfesor)
//                .toUriString();
//
//        restTemplate.exchange(
//                url,
//                HttpMethod.PATCH,
//                HttpEntity.EMPTY,
//                new ParameterizedTypeReference<Result<Map<String, Object>>>() {}
//        );
//        return "redirect:/profesor";
//    }

    /* ========================= ELIMINAR ========================= */
    @GetMapping("delete")
    public String Delete(@RequestParam int idProfesor) {
        restTemplate.exchange(
                "http://localhost:8080/profesoresapi/delete/{id}",
                HttpMethod.DELETE,
                HttpEntity.EMPTY,
                new ParameterizedTypeReference<Result<Map<String, Object>>>() {
        },
                idProfesor
        );
        return "redirect:/profesor";
    }

    /* ========================= BUSCAR POR MATERIA (vista de apoyo) ========================= */
    // Usa el endpoint del servidor: GET /profesoresapi/by-materia/{idmateria}
    @GetMapping("by-materia")
    public String ByMateria(Model model, @RequestParam int idMateria) {
        ResponseEntity<Result<List<Profesor>>> resp = restTemplate.exchange(
                "http://localhost:8080/profesoresapi/by-materia/{idMateria}",
                HttpMethod.GET,
                HttpEntity.EMPTY,
                new ParameterizedTypeReference<Result<List<Profesor>>>() {
        },
                idMateria
        );

        List<Profesor> lista = (resp.getStatusCode().is2xxSuccessful()
                && resp.getBody() != null
                && resp.getBody().correct
                && resp.getBody().object != null)
                ? resp.getBody().object
                : Collections.emptyList();

        model.addAttribute("profesores", lista);

        Map<String, Object> filtro = new HashMap<>();
        filtro.put("nombre", "");
        filtro.put("email", "");
        filtro.put("idMateria", idMateria);
        filtro.put("estatus", "");
        model.addAttribute("profesorbusqueda", filtro);

        // (Opcional) recarga materias para mantener el select
        try {
            ResponseEntity<Result<List<Materia>>> materiasResp = restTemplate.exchange(
                    "http://localhost:8080/materiaapi/All",
                    HttpMethod.GET,
                    HttpEntity.EMPTY,
                    new ParameterizedTypeReference<Result<List<Materia>>>() {
            }
            );
            model.addAttribute("materias",
                    (materiasResp.getStatusCode().is2xxSuccessful()
                    && materiasResp.getBody() != null
                    && materiasResp.getBody().correct
                    && materiasResp.getBody().object != null)
                    ? materiasResp.getBody().object
                    : Collections.emptyList());
        } catch (Exception ignore) {
            model.addAttribute("materias", Collections.emptyList());
        }

        return "ProfesorIndex";
    }

    @GetMapping("/detail/{idProfesor}")
    public String detail(Model model, @PathVariable int idProfesor) {
        // Profesor
        ResponseEntity<com.digis01.ClienteEscuela.ML.Result<com.digis01.ClienteEscuela.ML.Profesor>> profResp
                = restTemplate.exchange(
                        "http://localhost:8080/profesoresapi/{id}",
                        HttpMethod.GET,
                        HttpEntity.EMPTY,
                        new ParameterizedTypeReference<com.digis01.ClienteEscuela.ML.Result<com.digis01.ClienteEscuela.ML.Profesor>>() {
                },
                        idProfesor
                );

        com.digis01.ClienteEscuela.ML.Profesor p = null;
        if (profResp.getStatusCode().is2xxSuccessful()
                && profResp.getBody() != null
                && profResp.getBody().correct) {
            p = profResp.getBody().object;
        }
        if (p == null) {
            return "redirect:/profesor";
        }
        model.addAttribute("Profesor", p);

        // Materias para combos (cambio/asignación)
        ResponseEntity<com.digis01.ClienteEscuela.ML.Result<java.util.List<com.digis01.ClienteEscuela.ML.Materia>>> matResp
                = restTemplate.exchange(
                        "http://localhost:8080/materiaapi/All",
                        HttpMethod.GET,
                        HttpEntity.EMPTY,
                        new ParameterizedTypeReference<com.digis01.ClienteEscuela.ML.Result<java.util.List<com.digis01.ClienteEscuela.ML.Materia>>>() {
                }
                );
        List<com.digis01.ClienteEscuela.ML.Materia> materias = java.util.Collections.emptyList();
        if (matResp.getStatusCode().is2xxSuccessful()
                && matResp.getBody() != null
                && matResp.getBody().correct
                && matResp.getBody().object != null) {
            materias = matResp.getBody().object;
        }
        model.addAttribute("materias", materias);

        return "ProfesorDetail";
    }

    @GetMapping("materia/new")
    public String materiaNew(
            @RequestParam(required = false) Integer idProfesor,
            Model model
    ) {
        return "MateriaForm"; // Renderiza src/main/resources/templates/MateriaForm.html
    }

    /* ========================= MATERIA: CREAR ========================= */
    @PostMapping("materia/save")
    public String materiaAdd(
            @RequestParam String nombre,
            @RequestParam String clave,
            @RequestParam(defaultValue = "1") int activa,
            @RequestParam(defaultValue = "false") boolean asignar,
            @RequestParam(defaultValue = "0") int idProfesor,
            RedirectAttributes ra
    ) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> body = new HashMap<>();
        body.put("nombre", nombre);
        body.put("clave", clave);
        body.put("aciva", activa);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

        ResponseEntity<Result<Materia>> resp = restTemplate.exchange(
                "http://localhost:8080/materiaapi/agregar",
                HttpMethod.POST,
                entity,
                new ParameterizedTypeReference<Result<Materia>>() {
        }
        );

        Integer newId = null;
        if (resp.getStatusCode().is2xxSuccessful()
                && resp.getBody() != null
                && resp.getBody().correct
                && resp.getBody().object != null) {
            newId = resp.getBody().object.getIdmateria();
        }

        if (asignar && idProfesor > 0 && newId != null && newId > 0) {
            Map<String, Object> patch = new HashMap<>();
            patch.put("materiaId", newId);
            HttpEntity<Map<String, Object>> patchEntity = new HttpEntity<>(patch, headers);
            restTemplate.exchange(
                    "http://localhost:8080/profesoresapi/updateporcampo/{id}",
                    HttpMethod.PATCH,
                    patchEntity,
                    new ParameterizedTypeReference<Result<Map<String, Object>>>() {
            },
                    idProfesor
            );
            ra.addFlashAttribute("msgSuccess", "Materia creada y asignada al profesor.");
        } else {
            ra.addFlashAttribute("msgSuccess", "Materia creada correctamente.");
        }
        return "redirect:/profesor";
    }

    /* ========================= MATERIA: ACTUALIZAR ========================= */
    @PostMapping("materia/update")
    public String materiaUpdate(
            @RequestParam int idMateria,
            @RequestParam String nombre,
            @RequestParam String clave,
            @RequestParam(defaultValue = "1") int activa,
            @RequestParam int idProfesor
    ) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> body = new HashMap<>();
        body.put("nombre", nombre);
        body.put("clave", clave);
        body.put("aciva", activa); // servidor usa 'aciva'

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

        restTemplate.exchange(
                "http://localhost:8080/materiaapi/update/{id}",
                HttpMethod.PUT,
                entity,
                new ParameterizedTypeReference<Result<Materia>>() {
        },
                idMateria
        );

        return "redirect:/profesor/action/" + idProfesor;
    }

    /* ========================= MATERIA: ELIMINAR ========================= */
    @GetMapping("materia/delete")
    public String materiaDelete(@RequestParam int idMateria, @RequestParam int idProfesor) {
        restTemplate.exchange(
                "http://localhost:8080/materiaapi/delete/{id}",
                HttpMethod.DELETE,
                HttpEntity.EMPTY,
                new ParameterizedTypeReference<Result<Map<String, Object>>>() {
        },
                idMateria
        );
        // Opcional: quitar relación con el profesor (server: materiaId=0 -> null)
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> patch = new HashMap<>();
        patch.put("materiaId", 0);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(patch, headers);
        try {
            restTemplate.exchange(
                    "http://localhost:8080/profesoresapi/updateporcampo/{id}",
                    HttpMethod.PATCH,
                    entity,
                    new ParameterizedTypeReference<Result<Map<String, Object>>>() {
            },
                    idProfesor
            );
        } catch (Exception ignore) {
        }
        return "redirect:/profesor/action/" + idProfesor;
    }

    /* ========================= PROFESOR-MATERIA: ASIGNAR EXISTENTE ========================= */
    @GetMapping("materia/asignar")
    public String materiaAsignar(@RequestParam int idMateria, @RequestParam int idProfesor) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> patch = new HashMap<>();
        patch.put("materiaId", idMateria);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(patch, headers);

        restTemplate.exchange(
                "http://localhost:8080/profesoresapi/updateporcampo/{id}",
                HttpMethod.PATCH,
                entity,
                new ParameterizedTypeReference<Result<Map<String, Object>>>() {
        },
                idProfesor
        );
        return "redirect:/profesor/action/" + idProfesor;
    }

}
