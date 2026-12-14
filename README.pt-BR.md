<div align="center">
  <img src="assets/logo/plan_omega_logo_4x.png" alt="Plan Omega Logo" width="420" />

  # Plan Omega

  [English](README.md) · **Português** · [中文](README.zh-CN.md)

  **Planejador visual de produção no cliente, balanceador de produção por PL e calculadora de energia para Minecraft 1.20.1 (Forge) & GTCEu Modern.**

  [![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62B47A?style=flat-square)](https://www.minecraft.net/)
  [![Forge](https://img.shields.io/badge/Forge-47.4+-1E2D3D?style=flat-square)](https://files.minecraftforge.net/)
  [![Java](https://img.shields.io/badge/Java-17-ED8B00?style=flat-square)](https://adoptium.net/)
  [![License: MIT](https://img.shields.io/badge/License-MIT-blue?style=flat-square)](LICENSE)
  [![Release](https://img.shields.io/github/v/release/Type-Omega/PlanOmega?include_prereleases&style=flat-square)](https://github.com/Type-Omega/PlanOmega/releases)

</div>

---

## Visão geral

**Plan Omega** (`planomega`) é um mod **exclusivo do cliente** de planejamento de fábrica e balanceamento por PL para **GregTech Community Edition Modern (GTCEu Modern 7.5.3)** no Minecraft 1.20.1 Forge.

Monte cadeias de produção multi-etapa em um canvas infinito com pan e zoom, deixe o solver embutido de **Programação Linear (PL) ojAlgo** calcular as contagens exatas de máquinas, taxas de itens/fluidos e EU/t líquido, e configure tiers de voltagem do GTCEu, amperagens, bobinas de aquecimento e parallel hatches.

---

## Capturas de tela

| Cadeia de Aço no EBF (MV, Cupronickel 1800K) | Com Overclock para HV (4x EU/t, 2x Velocidade) |
|---|---|
| ![EBF Steel MV](docs/screenshots/ebf_steel_mv.png) | ![EBF Steel HV](docs/screenshots/ebf_steel_hv.png) |

| Seletor de Energia e Geradores GTCEu | Integração de Receitas EMI (Botão `+`) |
|---|---|
| ![Power Picker](docs/screenshots/power_picker.png) | ![EMI Steel](docs/screenshots/emi_steel.png) |

---

## Principais recursos

- **Canvas visual de nós**: Quadro com pan e zoom, planos em múltiplas abas, gavetas de produtos/ingredientes, roteamento ortogonal de conexões, `Arrange` e `Fit`.
- **Solver PL ojAlgo**: Calcula vazões exatas (`items/s`, `L/s`, `EU/t`), contagens de máquinas fracionárias ou fixadas e totais líquidos na visão geral.
- **Precisão do GTCEu Modern 7.5.3**:
  - Tiers de voltagem `ULV`–`MAX` (`GTValues.VN` / `GTValues.V`), orçamentos de amperagem, overclocks padrão e perfeitos, regra de 1 OC em ULV e piso de 1 tick.
  - Bobinas de aquecimento do EBF (`Cupronickel` 1800K → `Tritanium` 10800K) com 5% de desconto de EU/t por 900K de calor excedente e 1 OC perfeito por 1800K de calor excedente.
  - Parallel hatches (`4x`, `16x`, `64x`, `256x`), detecção de condições Cleanroom e Research.
- **Visão de Combustível e Energia GTCEu**: Geradores singleblock, Large/Extreme Combustion Engines, Large Boilers e Large Steam/Gas/Plasma Turbines alimentados diretamente pelas receitas reais de combustível do seu pack.
- **Suporte a EMI e JEI**: Clique em `+` nas visualizações de receitas ou pressione a tecla de adicionar receita ao passar o mouse sobre um item/fluido/receita.
- **Salvamento local e localização**: Salva automaticamente em `planomega/plans.json` e suporta `en_us`, `pt_br` e `zh_cn`.

---

## Dependências

- **Obrigatórias**:
  - Minecraft `1.20.1`
  - Forge `47.4+`
  - **GTCEu Modern** (`gtceu` `7.5.3+`)
- **Opcionais**:
  - **EMI** (`1.1.0+`) e/ou **JEI** (`15.0+`) para busca de receitas e botão `+`
  - **GTNA** (`0.5.3+`) para especificações dos multiblocks Large Steam em tempo de execução
  - **Applied Energistics 2** (`15.x`)

*Plan Omega é apenas do lado do cliente (`displayTest = "IGNORE_ALL_VERSION"`). Pode ser mantido instalado com segurança ao entrar em servidores sem o mod, e pula a inicialização em servidores dedicados.*

---

## Controles e comandos

| Ação | Tecla / Comando padrão |
|---|---|
| Abrir quadro do Plan Omega | `P` (ou `/planomega open`) |
| Adicionar receita sob o cursor no EMI/JEI | `Alt+P` (configurável em Controles) |
| Desfazer / Refazer | `Ctrl+Z` / `Ctrl+Y` |
| Excluir seleção | `Delete` / `Backspace` |
| Mover / Zoom | Arrastar com botão do meio (ou arrastar canvas) / Roda do mouse |

---

## Compilação

```bash
./gradlew build
```

O JAR do mod é gerado em `build/libs/planomega-0.1.0.jar`.

---

## Créditos

Portado de **[GTNH Planner](https://github.com/jackwrichards/gtnh-planner-mod)** (Licença MIT, veja [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)), adaptado para Minecraft 1.20.1 Forge e GTCEu Modern.
