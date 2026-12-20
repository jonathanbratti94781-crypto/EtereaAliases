# Roteiro de testes (servidor Paper 1.21.8, com backup)

## Inicialização
- [ ] Primeiro start cria `aliases.yml` e `messages.yml`.
- [ ] Log mostra os aliases registrados, sem conflitos.
- [ ] `aliases.yml` inválido desativa o plugin com erros claros.
- [ ] `config-version` ausente migra para 1 e cria `.backup`.

## Permissões e execução
- [ ] Jogador sem permissão não vê nem executa o alias.
- [ ] Subcomando sem permissão não aparece no help nem executa.
- [ ] Alias `PLAYER` executado pelo console: mensagem `player-required`.
- [ ] Alias `CONSOLE` funciona e não aceita argumento sem tipo.
- [ ] `player-only: true` bloqueia o console.

## Argumentos
- [ ] Menos argumentos que `required`: `insufficient-arguments`.
- [ ] Valor padrão é aplicado na posição correta.
- [ ] `INTEGER` com texto, `BOOLEAN` com valor inválido: `invalid-argument-type`.
- [ ] `PLAYER` com jogador offline: mensagem de erro.
- [ ] Argumento com `&c` não colore a mensagem de erro.
- [ ] `/alias sub.execute` (nome com ponto) responde `unknown-subcommand`.

## Sugestões
- [ ] Subcomandos sugeridos só se houver permissão.
- [ ] Jogadores online sugeridos na posição `PLAYER` (1º e 2º argumento).
- [ ] `true`/`false` sugeridos em `BOOLEAN`.
- [ ] Valor padrão sugerido na sua posição.
- [ ] Tudo acima também vale para alias criado por reload.

## Reload
- [ ] Reload com YAML inválido mantém a configuração anterior.
- [ ] Alias novo funciona sem reiniciar e aparece nas sugestões dos jogadores.
- [ ] Alias removido para de funcionar e some das sugestões.
- [ ] Alias removido e readicionado volta a funcionar ("reativado" no log).
- [ ] Alias novo que conflita com outro comando: aviso para quem executou.
- [ ] `/etereaaliases` sem permissão `etereaaliases.admin` é negado.
- [ ] `/minecraft:reload` (datapacks) mantém os aliases funcionando.
