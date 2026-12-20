# EtereaAliases

Sistema de aliases e subcomandos configuráveis para servidores Minecraft.

## Sobre

O **EtereaAliases** é um plugin desenvolvido para simplificar a criação e o gerenciamento de comandos personalizados em servidores Minecraft.

Com ele, é possível configurar aliases, definir permissões e executar comandos como jogador ou console, tudo por meio de um arquivo YAML.

## Compatibilidade

- Minecraft: 1.21.8
- Plataforma: Paper
- Java: 21

## Instalação

1. Baixe o arquivo `.jar` da versão desejada.
2. Coloque o arquivo na pasta `plugins` do servidor.
3. Inicie ou reinicie o servidor.
4. Edite o arquivo `plugins/EtereaAliases/aliases.yml` conforme necessário.

## Configuração

Os aliases são definidos no arquivo `aliases.yml`.

Você pode configurar:
- Nome do alias.
- Comandos executados.
- Permissões necessárias.
- Tipo de execução (jogador ou console).
- Argumentos e subcomandos.

## Compilação

Para compilar o projeto localmente, execute:

```bash
./gradlew build
```

No Windows:

```powershell
.\gradlew.bat build
```

O arquivo `.jar` será gerado em:

`build/libs/`

## Licença

Este projeto está licenciado sob a licença MIT. Consulte o arquivo [LICENSE](LICENSE) para mais informações.

---

Desenvolvido por **BrattiMC**.