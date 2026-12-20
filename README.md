# EtereaAliases

Sistema de aliases e subcomandos configuráveis para servidores Minecraft.

## Sobre

O **EtereaAliases** simplifica a criação de comandos personalizados. Pelo arquivo `aliases.yml` você define aliases, subcomandos, permissões, argumentos tipados e se o comando é executado como jogador ou como console.

## Compatibilidade

- Minecraft: 1.21.8
- Plataforma: Paper
- Java: 21

## Instalação

1. Baixe o arquivo `.jar` da versão desejada.
2. Coloque o arquivo na pasta `plugins` do servidor.
3. Inicie ou reinicie o servidor.
4. Edite `plugins/EtereaAliases/aliases.yml` (e, se quiser, `messages.yml`).
5. Aplique as mudanças com `/etereaaliases reload`.

## Comandos e permissões

| Comando | Permissão | Descrição |
|---|---|---|
| `/etereaaliases reload` | `etereaaliases.admin` | Recarrega `aliases.yml` e `messages.yml` |

As permissões dos aliases são as que você escreve em `permission:`. Permissões que não são declaradas por nenhum plugin ficam, por padrão, apenas para operadores; conceda-as com seu plugin de permissões (por exemplo, LuckPerms). Sem `permission:`, o alias é liberado para todos.

## Configuração do `aliases.yml`

```yaml
config-version: 1

aliases:
  anunciar:
    permission: "etereaaliases.anunciar"
    description: "Envia uma mensagem com um prefixo"
    arguments:
      required: 1
      defaults:
        2: "Servidor"
    execute:
      as: PLAYER
      command: "say [{arg:2}] {arg:1}"
```

### Propriedades de um alias

| Propriedade | Descrição |
|---|---|
| `permission` | Permissão necessária (opcional). |
| `description` | Descrição do comando (opcional, só em aliases, não em subcomandos). |
| `player-only` | `true` para bloquear o uso pelo console (opcional). |
| `execute` | `as: PLAYER` ou `CONSOLE` e `command: "..."` (sem a barra). Padrão: `PLAYER`. |
| `arguments` | Veja abaixo. |
| `subcommands` | Subcomandos. **Substitui** `execute`, `arguments` e `player-only` do alias, que devem ser definidos em cada subcomando. |

Nomes de aliases e subcomandos usam apenas letras minúsculas, números, `_` e `-`.

### Argumentos (`arguments`)

| Chave | Descrição |
|---|---|
| `required` | Quantidade de argumentos obrigatórios. |
| `defaults` | Valores padrão por posição (a partir do primeiro não obrigatório, sem lacunas). |
| `players` | Lista de posições que devem ser jogadores online. |
| `types` | Tipo por posição: `PLAYER`, `INTEGER`, `BOOLEAN` ou `TEXT`. |

### Placeholders

- `{arg:N}`: o N-ésimo argumento (já com os valores padrão aplicados).
- `{args}`: todos os argumentos, separados por espaço.

Cada argumento é uma única palavra (separada por espaços). Argumentos extras só chegam ao comando de destino se ele usar `{args}`.

### Segurança em execução como CONSOLE

Para impedir que jogadores injetem texto em comandos executados pelo console, ao usar `as: CONSOLE`:

- `{args}` **não é permitido**;
- cada `{arg:N}` precisa de tipo explícito em `arguments.types` ou `arguments.players`.

O tipo `TEXT` aceita qualquer palavra (inclusive seletores como `@a`). Prefira `PLAYER`, `INTEGER` ou `BOOLEAN` sempre que possível.

## Mensagens (`messages.yml`)

Todas as mensagens são configuráveis e usam códigos de cor com `&`. Os placeholders de cada mensagem (como `{player}`) são obrigatórios e validados. A mensagem `reload-conflict` é opcional.

## Reload

`/etereaaliases reload` valida os dois arquivos antes de aplicá-los. Se houver erro, a configuração anterior continua ativa e os problemas aparecem no console.

Limitações:

- Aliases **novos** são registrados sem reiniciar, mas não aparecem no help do Paper nem têm a versão com namespace (`etereaaliases:nome`).
- Aliases **removidos** ficam ocultos e deixam de funcionar; voltam a funcionar se forem readicionados.
- Mudar a `description` de um alias já registrado só tem efeito após reiniciar o servidor.
- Se um alias novo conflitar com um comando existente, ele é ignorado e o aviso aparece no reload.

## Compilação

```bash
./gradlew build
```

No Windows:

```powershell
.\gradlew.bat build
```

O arquivo `.jar` será gerado em `build/libs/`. A versão é definida uma única vez, em `build.gradle`, e copiada para o `plugin.yml`.

## Testes

Veja [TESTES.md](TESTES.md) para o roteiro de testes manuais antes de publicar uma versão.

## Licença

Este projeto está licenciado sob a licença MIT. Consulte o arquivo [LICENSE](LICENSE).

---

Desenvolvido por **BrattiMC**.
