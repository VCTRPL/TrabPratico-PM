# Sistema de Informação Hospitalar

Trabalho Prático de Programação Modular — Engenharia de Software, PUC Minas.

Sistema para gerenciar pacientes, profissionais da saúde, consultas, internações e quartos de um hospital de médio porte.

## Etapa atual

| Entrega | Local |
|---|---|
| Diagrama de classes | [`docs/diagrama-de-classes.md`](docs/diagrama-de-classes.md) |
| Cartões CRC | [`docs/cartoes-crc.docx`](docs/cartoes-crc.docx) |
| Front-end (telas sem funcionalidade) | [`frontend/`](frontend/index.html) |
| API REST em Spring Boot | [`sistema-hospitalar/`](sistema-hospitalar/pom.xml) |

## Arquitetura

Camadas Controller → Service → Repository → Model, com API REST em Spring Boot e persistência em banco relacional. O banco relacional foi escolhido porque o domínio é fortemente associado (paciente, profissional, consulta, internação e quarto) e depende de integridade referencial. Em desenvolvimento é usado o H2 em memória, então os dados são apagados quando a aplicação para.

## Como executar a API

É necessário ter o JDK 17 ou superior e o Maven instalados. A API sobe em `http://localhost:8080`.

```bash
cd sistema-hospitalar
mvn spring-boot:run
```

Com a API no ar, as telas de agendamento e filtros (`frontend/consultas.html`), de indicadores (`frontend/indicadores.html`), de internações (`frontend/internacoes.html`), de quartos (`frontend/quartos.html`) e de histórico (`frontend/historico.html`) já consomem os endpoints. Os principais são:

| Método | Rota | Uso |
|---|---|---|
| POST | `/consultas` | Agenda consulta de rotina, especializada ou emergência |
| PATCH | `/consultas/{id}/situacao` | Altera a situação (ex.: `CANCELADA`, que libera o horário) |
| POST | `/profissionais/{id}/procedimentos` | Agenda cirurgia com o cirurgião, opcionalmente reservando uma sala (`salaId`) |
| POST / GET | `/salas-cirurgicas` | Cadastra e lista salas cirúrgicas |
| GET | `/profissionais?data=&horario=` | Lista os profissionais livres no horário |
| GET | `/atendimentos?pacienteId=&profissionalId=&modalidade=&situacao=&inicio=&fim=` | Filtra atendimentos (todos os parâmetros são opcionais e podem ser combinados) |
| GET | `/atendimentos/emergencias?situacao=&profissionalId=` | Lista as emergências ordenadas por prioridade |
| GET | `/indicadores/consultas-realizadas?inicio=&fim=` | Total de consultas realizadas no período, por modalidade e por dia |
| GET | `/indicadores/atendimentos-por-modalidade?inicio=&fim=` | Quantidade de atendimentos (sem cancelados) por modalidade |
| GET | `/indicadores/atendimentos-por-profissional?inicio=&fim=` | Quantidade de atendimentos (sem cancelados) por profissional |
| POST | `/internacoes` | Interna o paciente em um quarto com vaga (ocupa a vaga) |
| POST | `/internacoes/{id}/alta` | Registra a alta (`dataAlta` opcional, padrão hoje) e libera a vaga do quarto |
| GET | `/internacoes?ativas=&pacienteId=&quartoId=` | Lista as internações, da entrada mais recente para a mais antiga |
| GET | `/internacoes/historico/{pacienteId}` | Histórico de internações do paciente: entrada, saída, quarto e dias de permanência |
| POST / PUT / GET | `/quartos` | Cadastra, edita e lista quartos (`?disponiveis=true&tipo=`) |
| GET | `/quartos/disponiveis?tipo=` | Quartos disponíveis para internação (com vaga) |
| GET | `/quartos/ocupacao` | Indicadores: quartos disponíveis e ocupados, leitos livres e taxa de ocupação, no geral e por tipo |

Parâmetros ausentes ou inválidos retornam 400, registros inexistentes retornam 404, conflitos de horário (profissional, paciente ou sala), quarto sem vagas (`QuartoSemVagasException`) e paciente já internado no período retornam 409 e profissional incompatível com a especialidade ou modalidade retorna 422, sempre com o campo `mensagem` explicando o motivo.

## Integrantes

- Victor Reis Silva de Paula
- João Pedro Silva Dantas
- José Victor Uliana
