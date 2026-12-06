package br.pucminas.hospital;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ApiFiltrosIndicadoresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    private long maria;
    private long joao;
    private long clinico;
    private long cardiologista;

    @BeforeEach
    void preparar() throws Exception {
        maria = criarPaciente("111.111.111-11");
        joao = criarPaciente("222.222.222-22");
        clinico = criarProfissional("CLINICO_GERAL", "CRM-1", null);
        cardiologista = criarProfissional("ESPECIALISTA", "CRM-2", "Cardiologia");

        long realizada = idDe(enviar("/consultas", rotina(maria, "2026-12-01", "09:00")));
        mudarSituacao(realizada, "EM_ATENDIMENTO");
        mudarSituacao(realizada, "CONCLUIDA");

        long cancelada = idDe(enviar("/consultas", rotina(joao, "2026-12-01", "10:00")));
        mudarSituacao(cancelada, "CANCELADA");

        enviar("/consultas", """
                {"tipo":"ESPECIALIZADA","pacienteId":%d,"profissionalId":%d,
                 "data":"2026-12-02","horario":"14:00","especialidade":"Cardiologia"}
                """.formatted(joao, cardiologista)).andExpect(status().isCreated());

        enviar("/consultas", emergencia(maria, "08:00", "BAIXA")).andExpect(status().isCreated());
        enviar("/consultas", emergencia(joao, "11:00", "CRITICA")).andExpect(status().isCreated());
    }

    // ---------- /atendimentos ----------

    @Test
    void listaAtendimentosDeUmPaciente() throws Exception {
        mvc.perform(get("/atendimentos").param("pacienteId", String.valueOf(maria)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].modalidade").value("EMERGENCIA"))
                .andExpect(jsonPath("$[1].modalidade").value("ROTINA"))
                .andExpect(jsonPath("$[1].pacienteNome").value("Maria Souza"));
    }

    @Test
    void listaConsultasDeUmProfissionalPorModalidade() throws Exception {
        mvc.perform(get("/atendimentos")
                        .param("profissionalId", String.valueOf(clinico))
                        .param("modalidade", "ROTINA", "ESPECIALIZADA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].situacao").value("CONCLUIDA"))
                .andExpect(jsonPath("$[1].situacao").value("CANCELADA"));
    }

    @Test
    void listaAtendimentosPorSituacaoEPeriodo() throws Exception {
        mvc.perform(get("/atendimentos").param("situacao", "aguardando"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/atendimentos").param("inicio", "2026-12-02").param("fim", "2026-12-02"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].modalidade").value("ESPECIALIZADA"));
    }

    @Test
    void emergenciasVemOrdenadasPorPrioridade() throws Exception {
        mvc.perform(get("/atendimentos/emergencias"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].prioridade").value("CRITICA"))
                .andExpect(jsonPath("$[1].prioridade").value("BAIXA"));
    }

    // ---------- /indicadores ----------

    @Test
    void indicadorDeConsultasRealizadasNoPeriodo() throws Exception {
        mvc.perform(get("/indicadores/consultas-realizadas").param("inicio", "2026-12-01").param("fim", "2026-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.porModalidade.ROTINA").value(1))
                .andExpect(jsonPath("$.porDia['2026-12-01']").value(1));
    }

    @Test
    void indicadorDeAtendimentosPorModalidadeIgnoraCancelados() throws Exception {
        mvc.perform(get("/indicadores/atendimentos-por-modalidade"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ROTINA").value(1))
                .andExpect(jsonPath("$.ESPECIALIZADA").value(1))
                .andExpect(jsonPath("$.EMERGENCIA").value(2))
                .andExpect(jsonPath("$.CIRURGIA").value(0));
    }

    @Test
    void indicadorDeAtendimentosPorProfissional() throws Exception {
        mvc.perform(get("/indicadores/atendimentos-por-profissional"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].profissionalId").value(clinico))
                .andExpect(jsonPath("$[0].total").value(3))
                .andExpect(jsonPath("$[0].porModalidade.EMERGENCIA").value(2))
                .andExpect(jsonPath("$[1].total").value(1));
    }

    // ---------- Tratador global de erros ----------

    @Test
    void parametroObrigatorioAusenteRetorna400() throws Exception {
        mvc.perform(get("/indicadores/consultas-realizadas").param("inicio", "2026-12-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("O parâmetro 'fim' é obrigatório."));
    }

    @Test
    void valorInvalidoNoParametroRetorna400() throws Exception {
        mvc.perform(get("/atendimentos").param("modalidade", "QUALQUER"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/atendimentos").param("inicio", "ontem"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void periodoInvertidoRetornaMensagemDeRegra() throws Exception {
        mvc.perform(get("/atendimentos").param("inicio", "2026-12-10").param("fim", "2026-12-01"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensagem").exists());
    }

    @Test
    void horarioOcupadoRetorna409() throws Exception {
        enviar("/consultas", rotina(joao, "2026-12-01", "09:00"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").exists());
    }

    @Test
    void profissionalIncompativelRetornaErroComMensagem() throws Exception {
        enviar("/consultas", """
                {"tipo":"ESPECIALIZADA","pacienteId":%d,"profissionalId":%d,
                 "data":"2026-12-03","horario":"14:00","especialidade":"Cardiologia"}
                """.formatted(maria, clinico))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensagem").exists());
    }

    @Test
    void recursoInexistenteRetorna404() throws Exception {
        mvc.perform(get("/consultas/999999")).andExpect(status().isNotFound());
    }

    // ---------- Auxiliares ----------

    private String rotina(long paciente, String data, String horario) {
        return """
                {"tipo":"ROTINA","pacienteId":%d,"profissionalId":%d,
                 "data":"%s","horario":"%s","motivo":"Check-up anual"}
                """.formatted(paciente, clinico, data, horario);
    }

    private String emergencia(long paciente, String horario, String prioridade) {
        return """
                {"tipo":"EMERGENCIA","pacienteId":%d,"profissionalId":%d,"data":"2026-12-01","horario":"%s",
                 "queixa":"Dor","prioridade":"%s"}
                """.formatted(paciente, clinico, horario, prioridade);
    }

    private void mudarSituacao(long consulta, String situacao) throws Exception {
        mvc.perform(patch("/consultas/" + consulta + "/situacao").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"situacao\":\"" + situacao + "\"}"))
                .andExpect(status().isOk());
    }

    private long criarPaciente(String cpf) throws Exception {
        return idDe(enviar("/pacientes", """
                {"nome":"Maria Souza","cpf":"%s","dataNascimento":"1985-03-12",
                 "telefone":"(31) 90000-0001","endereco":"Rua A, 10","email":"maria@email.com"}
                """.formatted(cpf)));
    }

    private long criarProfissional(String tipo, String registro, String area) throws Exception {
        String valorArea = area == null ? "null" : "\"" + area + "\"";
        return idDe(enviar("/profissionais", """
                {"tipo":"%s","nome":"Dra. Ana Lima","registroProfissional":"%s",
                 "telefone":"(31) 91111-0001","email":"ana@hospital.com","areaAtuacao":%s}
                """.formatted(tipo, registro, valorArea)));
    }

    private long idDe(ResultActions resultado) throws Exception {
        resultado.andExpect(status().isCreated());
        return json.readTree(resultado.andReturn().getResponse().getContentAsString()).get("id").asLong();
    }

    private ResultActions enviar(String rota, String corpo) throws Exception {
        return mvc.perform(post(rota).contentType(MediaType.APPLICATION_JSON).content(corpo));
    }
}
