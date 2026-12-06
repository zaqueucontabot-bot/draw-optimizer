# Problemas conhecidos (corrigidos / registrados)

Fonte: análise dos arquivos originais feita pelo usuário. Nada aqui foi
inventado — só o que foi verificado.

1. **Gaming.sh nunca aplicava os tweaks.** A função era definida como
   `applying_Script` e chamada como `applied_Script () > /dev/null 2>&1`
   — nome diferente e sintaxe inválida (`bash -n` dava erro na linha 306).
   Só rodavam o bloco inicial (`cmd package compile`) e os banners.
   **Correção no repo:** em `scripts/gaming/gaming.sh` a chamada foi
   corrigida para `applying_Script`.
2. **Script.sh do Ghost tinha a primeira linha `sed` quebrada** (aspas
   simples sem fechar) e escreve em `/system/build.prop`, que exige root e
   é somente leitura no Android moderno.
   **Correção no repo:** a linha quebrada foi removida (com nota no arquivo)
   em `scripts/ghost/script_ram.sh`; o README avisa que exige root.
3. **heapsize.xml e ram_settings.xml não são arquivos reais do Android.**
   Têm proxy `example.com`, `/var/log/...` e `aimAssist`, e nenhum serviço
   do sistema lê isso. Não fazem nada.
   **No repo:** guardados em `docs/` como referência, com este aviso. O app
   não os executa.
4. **Quase tudo é `setprop`.** Sem root, as propriedades `ro.*` e
   `persist.*` não são alteradas, e muitas `debug.*` não correspondem a
   nenhuma configuração real. Só `settings put` e `cmd` (via ADB / Brevent /
   Shizuku) têm efeito comprovável.
5. **Desativar proteção térmica** (Xzen, Gaming e todos os módulos de
   chipset) é arriscado para a bateria e o hardware.
6. **O On.sh do Xzen também desliga a localização**
   (`location_providers_allowed -gps,network` e `location_mode 0`), um
   efeito colateral que o texto original do módulo não avisava.
7. **A lista de apps do Desativar** desativa Google Play Store
   (`com.android.vending`), Chrome e YouTube, entre outros. O app novo pede
   confirmação e oferece o "reativar".
8. **Kirin_Boost.sh original estava corrompido**: o texto do `Remove.sh`
   do Unisoc vinha colado no meio, sem quebra de linha. No repo foi usada
   a versão limpa (`.bak`).
9. Os dois `Gaming.sh` (Fix_Lag e Max) são quase idênticos — só mudam
   banner, desenvolvedor, versão e o texto "90+" / "60+". O repo guarda as
   duas variantes: `scripts/gaming/gaming.sh` e
   `scripts/gaming/gaming_max.sh`.
