# Instruções para o Copilot / DeepSeek neste repositório

Leia integralmente `AGENTS.md` e `docs/backlog-nfse.md` antes de qualquer alteração e siga essas regras sem exceção. Em caso de conflito entre uma instrução pontual e o `AGENTS.md`, pare e pergunte ao Marcus.

## Foco atual

- Foco em **NFS-e nacional**. A **NF-e está pausada** (decisão do Marcus em 2026-12-10): não altere código, testes ou documentação de NF-e, salvo se a tarefa disser isso explicitamente ou for indispensável para a tarefa de NFS-e — nesse caso, registre o motivo no PR.

## Como executar

1. Execute **somente uma tarefa por vez**, a próxima pronta do backlog, na ordem. Não junte tarefas nem antecipe as seguintes.
2. Trabalhe em branch nova a partir da `main` atualizada, com nome curto e descritivo (ex.: `feat/nfse-01-fontes-leiaute-xsd`). Nada de commit direto na `main`; não faça merge.
3. Implemente exatamente os critérios de aceite da tarefa. Se um critério estiver errado ou incompleto, proponha a mudança no PR — nunca altere o critério silenciosamente para "passar".
4. Itere sozinho até verde: corrija erros de compilação e de teste causados pela sua alteração, rode a suíte completa (`mvn test`) e reporte o resultado real, incluindo falhas pré-existentes.
5. Faça a menor alteração possível para concluir somente a tarefa em questão.

## Regras fiscais inegociáveis

- Nunca invente regra fiscal, campo, tag, código, alíquota, endpoint, versão de leiaute ou vigência. Toda afirmação fiscal precisa de **fonte oficial** (Receita Federal, Comitê Gestor da NFS-e, Portal da NF-e/SEFAZ, município) registrada com versão da NT/leiaute e vigência.
- Se uma informação não puder ser confirmada em fonte oficial, registre como pendência explícita, sem presumir.
- Leiaute versionado: nova NT/leiaute entra como nova versão, sem sobrescrever a anterior. XSDs oficiais versionados no repo.
- XML gerado/alterado exige validação contra o XSD oficial da versão, golden file atualizado e justificado, e cobertura do caminho feliz e das rejeições relevantes.
- Nada de perda silenciosa de dado fiscal: campo informado e não suportado deve ser rejeitado explicitamente.
- Ambiente padrão é homologação. Produção só com autorização explícita do Marcus registrada na tarefa.

## Segurança

- Nunca inclua certificado A1, senha, token, chave ou dado real de contribuinte no repositório, em prompt, issue, PR, teste ou fixture. Use dados fictícios claramente identificados.
- Não desative validação TLS nem afrouxe parsing de XML (XXE/DOCTYPE) para "fazer funcionar".

## Código

- Java 21 + Spring Boot, Maven. Domínio sem conceitos de XML/JAXB/HTTP; adaptadores ao redor do domínio.
- NFS-e é módulo separado da NF-e: compartilhe apenas infraestrutura genuinamente comum (assinatura, armazenamento, auditoria).
- Sem dependência nova sem justificar no PR.

## Entrega no PR

Ao final, apresente no PR: resumo do que foi feito, tarefa do backlog correspondente, arquivos alterados, fontes oficiais utilizadas (com versão/vigência), comandos executados e resultado dos testes/XSD, XML de exemplo quando gerar XML, o que ficou de fora e pendências. Não faça merge — o Marcus aprova.
