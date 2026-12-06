package br.pucminas.hospital;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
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
class ApiAgendamentosIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Test
    void pacienteNaoTemDuasConsultasAoMesmoTempo() throws Exception {
        long maria = criarPaciente("111.111.111-11");
        long clinico = criarProfissional("CLINICO_GERAL", "CRM-1", null);
        long cardiologista = criarProfissional("ESPECIALISTA", "CRM-2", "Cardiologia");
        enviar("/consultas", rotina(maria, clinico, "09:00")).andExpect(status().isCreated());

        enviar("/consultas", especializada(maria, cardiologista, "Cardiologia", "09:15"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("O paciente Maria Souza já possui um atendimento nesse horário."));
        enviar("/consultas", especializada(maria, cardiologista, "Cardiologia", "09:30"))
                .andExpect(status().isCreated());
    }

    @Test
    void profissionalNaoAceitaConsultaQueSobrepoeOutra() throws Exception {
        long maria = criarPaciente("111.111.111-11");
        long joao = criarPaciente("222.222.222-22");
        long clinico = criarProfissional("CLINICO_GERAL", "CRM-1", null);
        enviar("/consultas", rotina(maria, clinico, "09:00")).andExpect(status().isCreated());

        enviar("/consultas", rotina(joao, clinico, "09:10"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem", containsString("já possui um atendimento nesse horário")));
    }

    @Test
    void consultasSimultaneasComPessoasDiferentesSaoAceitas() throws Exception {
        long maria = criarPaciente("111.111.111-11");
        long joao = criarPaciente("222.222.222-22");
        long clinico1 = criarProfissional("CLINICO_GERAL", "CRM-1", null);
        long clinico2 = criarProfissional("CLINICO_GERAL", "CRM-2", null);

        enviar("/consultas", rotina(maria, clinico1, "09:00")).andExpect(status().isCreated());
        enviar("/consultas", rotina(joao, clinico2, "09:00")).andExpect(status().isCreated());
    }

    @Test
    void especialidadeIncompativelRetorna422ComMensagem() throws Exception {
        long maria = criarPaciente("111.111.111-11");
        long cardiologista = criarProfissional("ESPECIALISTA", "CRM-1", "Cardiologia");

        enviar("/consultas", especializada(maria, cardiologista, "Ortopedia", "14:00"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensagem", containsString("Ortopedia")));
    }

    @Test
    void profissionalNaoHabilitadoParaCirurgiaRetorna422() throws Exception {
        long maria = criarPaciente("111.111.111-11");
        long clinico = criarProfissional("CLINICO_GERAL", "CRM-1", null);

        enviar("/profissionais/" + clinico + "/procedimentos", cirurgia(maria, null, "08:00", "Cardíaca"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensagem").value("O profissional Dr. Carlos Dias não é habilitado para cirurgia."));
    }

    @Test
    void tipoDeCirurgiaPrecisaBaterComAAreaDoCirurgiao() throws Exception {
        long maria = criarPaciente("111.111.111-11");
        long cirurgiao = criarProfissional("CIRURGIAO", "CRM-1", "Cardíaca");

        enviar("/profissionais/" + cirurgiao + "/procedimentos", cirurgia(maria, null, "08:00", "Ortopédica"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void salaCirurgicaNaoEhReservadaDuasVezesNoMesmoPeriodo() throws Exception {
        long maria = criarPaciente("111.111.111-11");
        long joao = criarPaciente("222.222.222-22");
        long cirurgiao1 = criarProfissional("CIRURGIAO", "CRM-1", "Cardíaca");
        long cirurgiao2 = criarProfissional("CIRURGIAO", "CRM-2", "Cardíaca");
        long sala = criarSala("Sala 1");
        long outraSala = criarSala("Sala 2");

        enviar("/profissionais/" + cirurgiao1 + "/procedimentos", cirurgia(maria, sala, "08:00", "Cardíaca"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.salaNome").value("Sala 1"));

        enviar("/profissionais/" + cirurgiao2 + "/procedimentos", cirurgia(joao, sala, "10:00", "Cardíaca"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("A sala cirúrgica Sala 1 já está reservada nesse período."));
        enviar("/profissionais/" + cirurgiao2 + "/procedimentos", cirurgia(joao, outraSala, "10:00", "Cardíaca"))
                .andExpect(status().isCreated());
    }

    @Test
    void cirurgiaCanceladaLiberaASala() throws Exception {
        long maria = criarPaciente("111.111.111-11");
        long joao = criarPaciente("222.222.222-22");
        long cirurgiao1 = criarProfissional("CIRURGIAO", "CRM-1", "Cardíaca");
        long cirurgiao2 = criarProfissional("CIRURGIAO", "CRM-2", "Cardíaca");
        long sala = criarSala("Sala 1");

        long primeira = idDe(enviar("/profissionais/" + cirurgiao1 + "/procedimentos",
                cirurgia(maria, sala, "08:00", "Cardíaca")));
        enviar("/procedimentos/" + primeira + "/cancelar", "").andExpect(status().isOk());

        enviar("/profissionais/" + cirurgiao2 + "/procedimentos", cirurgia(joao, sala, "08:00", "Cardíaca"))
                .andExpect(status().isCreated());
    }

    @Test
    void pacienteEmCirurgiaNaoPodeTerConsultaNoMesmoPeriodo() throws Exception {
        long maria = criarPaciente("111.111.111-11");
        long cirurgiao = criarProfissional("CIRURGIAO", "CRM-1", "Cardíaca");
        long clinico = criarProfissional("CLINICO_GERAL", "CRM-2", null);
        enviar("/profissionais/" + cirurgiao + "/procedimentos", cirurgia(maria, null, "08:00", "Cardíaca"))
                .andExpect(status().isCreated());

        enviar("/consultas", rotina(maria, clinico, "11:00")).andExpect(status().isConflict());
    }

    @Test
    void cadastraEListaSalasSemRepetirNome() throws Exception {
        criarSala("Sala 2");
        criarSala("Sala 1");

        enviar("/salas-cirurgicas", "{\"nome\":\"sala 1\"}").andExpect(status().isConflict());
        mvc.perform(get("/salas-cirurgicas"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].nome").value("Sala 1"));
    }

    private long criarSala(String nome) throws Exception {
        return idDe(enviar("/salas-cirurgicas", "{\"nome\":\"" + nome + "\"}").andExpect(status().isCreated()));
    }

    private long criarPaciente(String cpf) throws Exception {
        return idDe(enviar("/pacientes", """
                {"nome":"Maria Souza","cpf":"%s","dataNascimento":"1985-03-12",
                 "telefone":"(31) 90000-0001","endereco":"Rua A, 10","email":"maria@email.com"}
                """.formatted(cpf)).andExpect(status().isCreated()));
    }

    private long criarProfissional(String tipo, String registro, String area) throws Exception {
        String valorArea = area == null ? "null" : "\"" + area + "\"";
        return idDe(enviar("/profissionais", """
                {"tipo":"%s","nome":"Dr. Carlos Dias","registroProfissional":"%s",
                 "telefone":"(31) 91111-0001","email":"carlos@hospital.com","areaAtuacao":%s}
                """.formatted(tipo, registro, valorArea)).andExpect(status().isCreated()));
    }

    private long idDe(ResultActions resultado) throws Exception {
        return json.readTree(resultado.andReturn().getResponse().getContentAsString()).get("id").asLong();
    }

    private ResultActions enviar(String rota, String corpo) throws Exception {
        return mvc.perform(post(rota).contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private String rotina(long paciente, long profissional, String horario) {
        return """
                {"tipo":"ROTINA","pacienteId":%d,"profissionalId":%d,
                 "data":"2027-03-10","horario":"%s","motivo":"Check-up anual"}
                """.formatted(paciente, profissional, horario);
    }

    private String especializada(long paciente, long profissional, String especialidade, String horario) {
        return """
                {"tipo":"ESPECIALIZADA","pacienteId":%d,"profissionalId":%d,
                 "data":"2027-03-10","horario":"%s","especialidade":"%s"}
                """.formatted(paciente, profissional, horario, especialidade);
    }

    private String cirurgia(long paciente, Long sala, String horario, String tipo) {
        return """
                {"pacienteId":%d,"data":"2027-03-10","horario":"%s","terminoPrevisto":"2027-03-10T12:00:00",
                 "descricao":"Troca de válvula mitral","tipoCirurgia":"%s","salaId":%s}
                """.formatted(paciente, horario, tipo, sala == null ? "null" : sala.toString());
    }
}
