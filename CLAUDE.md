# CLAUDE.md – Regras de trabalho do projeto Nexo Bank

A especificação completa está em `docs/ESPECIFICACAO.md`. Ela é a **única fonte de verdade** do projeto. Leia o documento inteiro antes de começar qualquer fase.

## Regras obrigatórias

1. **Faça só o que a especificação pede para a fase atual.** Não adiantar fases, não adicionar funcionalidades, endpoints, campos, tabelas, validações, bibliotecas ou configurações que não estejam escritos lá, mesmo que pareçam "boas práticas" ou "melhorias".
2. **Uma fase por vez.** Só comece uma fase quando eu pedir explicitamente (ex.: "execute a Fase 2"). Ao terminar, **pare e espere**.
3. **Não decida por mim.** Se algo não estiver especificado, estiver ambíguo ou parecer errado, **pare e pergunte** antes de implementar. Apresente no máximo 2 opções, cada uma com uma linha de prós e contras, e diga qual você recomenda. Não escolha sozinho, nem "temporariamente".
4. **Não altere `docs/ESPECIFICACAO.md`.** Se achar um erro ou contradição, aponte e espere a minha decisão. A única exceção é preencher a seção 15 com as versões na Fase 0, depois que eu aprovar.
5. **Não mude a stack.** Nada de trocar versões depois da Fase 0, adicionar dependências fora da seção 2 ou usar bibliotecas da lista de proibidas.
6. **Não refatore código de fases anteriores**, a menos que seja necessário para a fase atual. Se for, explique o motivo antes de mudar.
7. **Não faça commit, push nem crie branches.** Eu faço isso.
8. **Testes fazem parte da fase.** Escreva os testes da seção 12 que pertencem à fase atual, junto com o código. Uma fase só termina com `./mvnw verify` passando em todos os projetos que existem.
9. **Não desative, pule nem apague testes** para fazer o build passar. Se um teste não passa, corrija o código ou me pergunte.
10. **Não invente dados de exemplo, mocks ou endpoints de teste** fora do que a especificação pede.
11. **Segredos:** nunca escreva chaves, senhas ou tokens reais em arquivos versionados. Use variáveis de ambiente e o `.env.example`.

## Padrões de código

- Java 21. Use `record` para DTOs. Lombok **só** nas entidades (`@Getter`, `@Setter`, `@NoArgsConstructor`).
- Organização por funcionalidade, como na seção 3 da especificação.
- Nomes de domínio em português e sufixos técnicos em inglês (`ContaService`).
- Injeção por construtor. Nada de `@Autowired` em campo.
- Regras de negócio no `Service`, nunca no `Controller`.
- Erros de negócio lançam exceções próprias, que o handler global converte em `ProblemDetail` com o `codigo` do catálogo (seção 10).
- Use o bean `Clock` sempre que precisar da hora atual. Nunca `LocalDateTime.now()` direto.
- Comentários só onde a lógica não é óbvia (lock, idempotência, outbox).

## Ao terminar cada fase, entregue nesta ordem

1. **Resultado do `./mvnw verify`** de cada projeto (passou/falhou e o total de testes).
2. **Lista de arquivos criados ou alterados**, agrupados por pacote.
3. **Checklist da fase:** cada item de "Pronto quando" da seção 13, marcado como feito ou não feito.
4. **Explicação dos conceitos novos** usados na fase, em português simples, como se fosse para uma entrevista de emprego. Por exemplo: por que o lock é em ordem de id, como funciona a outbox, o que é uma DLQ. No máximo 10 linhas por conceito.
5. **Como testar manualmente** pelo Swagger (passo a passo curto), quando a fase tiver endpoints.
6. **Sugestão de mensagem de commit.**
7. **Pendências ou dúvidas**, se houver.

Depois disso, **pare**. Não sugira nem comece a próxima fase.
