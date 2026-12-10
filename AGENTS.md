# AGENTS.md — regras para agentes e LLM neste repositório

Este arquivo vale para qualquer agente/LLM que trabalhe neste repo: Muse,
LLM no VS Code (Copilot, Cline, Continue etc.) e automações. Em caso de
conflito entre uma instrução pontual e este arquivo, pare e pergunte ao Marcus.

## Foco atual

- **Foco: NFS-e nacional.** O backlog executável está em
  [`docs/backlog-nfse.md`](docs/backlog-nfse.md).
- **NF-e está pausada** (decisão do Marcus em 2026-12-10). Não faça
  refatorações oportunistas no código de NF-e, não "aproveite a viagem" para
  mexer em NF-e e não quebre os testes existentes dela. Só toque em NF-e se a
  tarefa disser isso explicitamente ou se for indispensável para a tarefa de
  NFS-e — e, nesse caso, registre o motivo no PR.

## Como trabalhar

1. **Uma tarefa por vez.** Pegue a próxima tarefa pronta do backlog, na ordem.
   Não junte duas tarefas no mesmo PR e não antecipe tarefas futuras.
2. **Branch + PR sempre.** Nada de commit direto na `main`. Branch curta e
   descritiva (ex.: `feat/nfse-dps-xml`), PR pequeno e revisável.
3. **Critérios de aceite são contrato.** Implemente exatamente o que a tarefa
   pede. Se um critério estiver errado ou incompleto, proponha a mudança no
   PR — nunca altere o critério silenciosamente para "passar".
4. **Itere até verde sozinho.** Erros de compilação e de teste são seus para
   corrigir dentro da tarefa, sem pedir ajuda a cada falha. Só escale quando
   faltar decisão de negócio/fiscal ou acesso.
5. **Evidências no PR.** Todo PR traz: resumo do que mudou, tarefa do backlog
   correspondente, comandos executados e resultado (testes/XSD), XML de
   exemplo quando gerar XML, e o que ficou de fora.

## Regras fiscais (inegociáveis)

- **Nunca invente regra fiscal.** Campo, tag, código, alíquota, endpoint,
  prazo ou comportamento de rejeição só entra com **fonte oficial**
  (Receita Federal, Comitê Gestor da NFS-e, Portal da NF-e/SEFAZ, município)
  registrada com **versão do leiaute/NT e vigência**.
- Se a fonte não confirmar, registre como **pendência de verificação** no
  backlog/PR em vez de chutar. "Provavelmente é assim" não é especificação.
- **Leiaute versionado:** mudança de leiaute/NT entra como nova versão
  (schemas, mapeamentos e testes próprios), sem sobrescrever a anterior.
- **XSD + golden XML + testes são obrigatórios** para qualquer geração ou
  alteração de XML: validar contra o XSD oficial da versão, manter XMLs de
  referência (golden files) e cobrir o caminho feliz e as rejeições
  relevantes. Mudou o XML gerado, o golden acusa e o PR explica por quê.
- **Nada de perda silenciosa de dado fiscal:** campo informado e não
  suportado deve ser rejeitado explicitamente, nunca descartado.
- Ambiente de **homologação** é o padrão de desenvolvimento. Produção só com
  autorização explícita do Marcus, registrada na tarefa.

## Segurança

- **Segredos e certificados fora do repo e fora do alcance da LLM:**
  certificado A1, senhas, tokens e chaves vivem em cofre/variáveis de
  ambiente do operador. Nunca commite, nunca cole em prompt, issue ou PR,
  nunca peça ao Marcus pelo chat.
- Não desative validação de certificado TLS nem afrouxe parsing de XML
  (XXE/DOCTYPE) para "fazer funcionar".
- Dados reais de contribuinte não entram em teste, fixture ou exemplo; use
  dados fictícios claramente identificados.

## Código

- Java 21 + Spring Boot, Maven. Rode a suíte completa antes de abrir o PR
  (`mvn test`) e reporte o resultado real, incluindo falhas pré-existentes.
- Domínio sem conceitos de XML/JAXB/HTTP; adaptadores (XML, assinatura,
  transmissão) ao redor do domínio, como já é feito na NF-e.
- NFS-e é módulo separado da NF-e: compartilhe apenas infraestrutura
  genuinamente comum (assinatura, armazenamento, auditoria), sem acoplar os
  domínios.
- Sem dependência nova sem justificar no PR (o que resolve, alternativas,
  manutenção).

## Critério de pronto (definition of done)

Uma tarefa só está pronta quando:

- [ ] critérios de aceite da tarefa atendidos, um a um;
- [ ] testes novos/ajustados cobrindo o comportamento, suíte completa verde;
- [ ] XML validado contra o XSD oficial da versão, quando aplicável, com
      golden file atualizado e justificado;
- [ ] fonte oficial + versão/vigência registradas para toda regra fiscal nova;
- [ ] nenhum segredo, certificado ou dado real no diff;
- [ ] PR com evidências (resumo, comandos, resultados, XML de exemplo);
- [ ] backlog atualizado (tarefa marcada e pendências registradas).
