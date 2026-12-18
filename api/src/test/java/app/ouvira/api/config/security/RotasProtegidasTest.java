package app.ouvira.api.config.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.Import;
import org.springframework.core.MethodIntrospector;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Controller;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Toda rota da API exige login, menos as da lista {@link #PUBLICAS}. O teste acha as rotas sozinho, lendo os
 * controllers como o Spring lê ({@link RequestMappingHandlerMapping}), e chama cada uma sem token contra o
 * {@link SecurityConfig} de verdade. Rota nova fora da lista e liberada sem login faz o teste falhar.
 * Os controllers de verdade não sobem aqui: um controller de teste responde 200 a tudo que a segurança deixar passar.
 */
@WebMvcTest(controllers = RotasProtegidasTest.TudoOk.class)
@Import({SecurityConfig.class, RotasProtegidasTest.TudoOk.class})
class RotasProtegidasTest {

    /**
     * Rotas que respondem sem login ("MÉTODO /padrão"). Antes de pôr uma rota aqui, confira que ela tem a sua própria
     * proteção (segredo, assinatura, token no link) ou que não mostra nada de ninguém.
     */
    static final Set<String> PUBLICAS = Set.of(
            // login
            "POST /api/auth/email/start", "POST /api/auth/email/verify", "POST /api/auth/google",
            "POST /api/auth/logout",   // não faz nada no servidor (o JWT é stateless)
            // lista de espera e catálogo de planos
            "POST /api/waitlist", "GET /api/waitlist/confirm", "GET /api/plans",
            // links públicos: o token do link ou do e-mail é a chave
            "GET /api/public/share/{token}", "GET /api/public/unsubscribe", "GET /api/public/transcricao/{token}", "GET /api/public/descadastro", "POST /api/public/descadastro",
            // avisos do Google e da Microsoft sobre a agenda (validados pelo canal registrado)
            "POST /api/public/calendar/google/push", "POST /api/public/calendar/microsoft/push",
            // volta do OAuth: o usuário vai no state assinado
            "GET /api/calendar/{tipo}/callback", "GET /api/integrations/{tipo}/callback",
            // webhook da Stripe: assinatura do corpo
            "POST /api/billing/webhook",
            // robô: header X-Bot-Token
            "POST /api/internal/bot/claim", "POST /api/internal/bot/sessions/{id}/status",
            "POST /api/internal/bot/sessions/{id}/audio", "POST /api/internal/bot/sessions/{id}/opt-out",
            "POST /api/internal/bot/sessions/{id}/participants", "POST /api/internal/bot/sessions/{id}/speakers",
            // servidor MCP: token pessoal (ouv_...), checado no McpController
            "GET /mcp", "POST /mcp", "DELETE /mcp");

    @Autowired MockMvc mvc;

    @Test
    void achaAsRotasDosControllers() throws Exception {
        List<String> rotas = rotas();
        assertTrue(rotas.size() > 100, "achou só " + rotas.size() + " rotas: a leitura dos controllers quebrou?");
        assertTrue(rotas.contains("GET /api/meetings/{id}"), rotas.toString());
        List<String> sobrando = PUBLICAS.stream().filter(r -> !rotas.contains(r)).sorted().toList();
        assertEquals(List.of(), sobrando, "rotas da lista de públicas que não existem mais: tire da lista");
    }

    @Test
    void semLoginSoAsRotasPublicasRespondem() throws Exception {
        List<String> erradas = new ArrayList<>();
        for (String rota : rotas()) {
            int status = chamar(rota, null);
            int esperado = PUBLICAS.contains(rota) ? 200 : 401;
            if (status != esperado) erradas.add(rota + " respondeu " + status + " sem login (esperado " + esperado + ")");
        }
        assertEquals(List.of(), erradas, "rota liberada sem login fora da lista de públicas, ou pública bloqueada");
    }

    @Test
    void rotasDeAdminNegamUsuarioComum() throws Exception {
        List<String> admin = rotas().stream().filter(r -> r.contains(" /api/admin/")).toList();
        assertFalse(admin.isEmpty(), "nenhuma rota de admin encontrada");
        var comum = new UsernamePasswordAuthenticationToken(new AuthUser(1L, "ana@x.com"), null, List.of());
        var adm = new UsernamePasswordAuthenticationToken(new AuthUser(2L, "davi@x.com"), null,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        List<String> erradas = new ArrayList<>();
        for (String rota : admin) {
            int s = chamar(rota, comum);
            if (s != 404) erradas.add(rota + " respondeu " + s + " para usuário comum (esperado 404, como rota inexistente)");
            s = chamar(rota, adm);
            if (s != 200) erradas.add(rota + " respondeu " + s + " para o admin (esperado 200)");
        }
        assertEquals(List.of(), erradas);
    }

    @Test
    void rotaLogadaNaoPrecisaDeAdmin() throws Exception {
        var comum = new UsernamePasswordAuthenticationToken(new AuthUser(1L, "ana@x.com"), null, List.of());
        assertEquals(200, chamar("GET /api/meetings/{id}", comum));
    }

    /** Chama a rota trocando as variáveis do caminho por valores de exemplo; devolve o status. */
    private int chamar(String rota, UsernamePasswordAuthenticationToken quem) throws Exception {
        String[] partes = rota.split(" ", 2);
        String caminho = partes[1].replaceAll("\\{[^}]+}", "1").replace("**", "x").replace("*", "x");
        var req = request(HttpMethod.valueOf(partes[0]), caminho);
        if (quem != null) req = req.with(authentication(quem));
        return mvc.perform(req).andReturn().getResponse().getStatus();
    }

    /** Todas as rotas ("MÉTODO /padrão") dos controllers do pacote app.ouvira.api. */
    static List<String> rotas() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(Controller.class));
        var leitor = new LeitorDeRotas();
        Set<String> rotas = new TreeSet<>();
        for (var bean : scanner.findCandidateComponents("app.ouvira.api")) {
            Class<?> type = ClassUtils.forName(bean.getBeanClassName(), RotasProtegidasTest.class.getClassLoader());
            if (type.getProtectionDomain().getCodeSource().getLocation().toString().contains("test-classes")) continue;
            Map<Method, RequestMappingInfo> infos = MethodIntrospector.selectMethods(type,
                    (MethodIntrospector.MetadataLookup<RequestMappingInfo>) m -> leitor.info(m, type));
            for (RequestMappingInfo info : infos.values()) {
                Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
                for (String pattern : info.getPatternValues()) {
                    if (methods.isEmpty()) rotas.add("GET " + pattern);
                    for (RequestMethod m : methods) rotas.add(m + " " + pattern);
                }
            }
        }
        return new ArrayList<>(rotas);
    }

    /** Expõe o cálculo de rota do Spring, o mesmo que ele usa ao registrar os controllers. */
    static final class LeitorDeRotas extends RequestMappingHandlerMapping {
        RequestMappingInfo info(Method method, Class<?> type) {
            return getMappingForMethod(method, type);
        }
    }

    @RestController
    static class TudoOk {
        @RequestMapping("/**")
        ResponseEntity<Void> ok() {
            return ResponseEntity.ok().build();
        }
    }
}
