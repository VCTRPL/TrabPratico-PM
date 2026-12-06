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

Com a API no ar, as telas de agendamento e filtros (`frontend/consultas.html`) e de indicadores (`frontend/indicadores.html`) já consomem os endpoints. Os principais são:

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

Parâmetros ausentes ou inválidos retornam 400, registros inexistentes retornam 404, conflitos de horário (profissional, paciente ou sala) retornam 409 e profissional incompatível com a especialidade ou modalidade retorna 422, sempre com o campo `mensagem` explicando o motivo.

## Integrantes

- Victor Reis Silva de Paula
- João Pedro Silva Dantas
- José Victor Uliana
