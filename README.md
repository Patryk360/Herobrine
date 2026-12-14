# Herobrine

[![CI](https://github.com/Patryk360/Herobrine/actions/workflows/ci.yml/badge.svg?branch=dev)](https://github.com/Patryk360/Herobrine/actions/workflows/ci.yml)

Plugin na Paper dodający Herobrine'a: przywołujesz go totemem, a potem broni totemu i co jakiś czas urządza graczom losowe, niepokojące eventy.

## Wymagania

- Paper 1.21.10
- Java 21

## Budowanie

```bash
./gradlew build
```

Gotowy jar ląduje w `build/libs/`. Do testów lokalnych służy `./gradlew runServer`, który stawia serwer Paper 1.21.10 z pluginem.

## Przywołanie Herobrine'a

Zbuduj totem i podpal netherrack na jego środku:

1. Podstawa 3×3 ze złotych bloków, ze mchem (mossy cobblestone) na środku.
2. Na mchu postaw netherrack.
3. Na złotych blokach po czterech stronach netherracku (północ, południe, wschód, zachód) postaw redstone torche.
4. Podpal górę netherracku zapalniczką.

Herobrine pojawi się przy graczu, który podpalił totem. Dopóki totem stoi, Herobrine wraca po śmierci po czasie z configu i atakuje graczy podchodzących do totemu. Zniszczenie bloku totemu wyłącza go i usuwa Herobrine'a.

## Eventy

Co `tp-timeout` sekund Herobrine losuje jeden event dla losowego gracza:

`cage`, `creeper`, `minion`, `grave`, `drop`, `tp`, `sign`, `stalker`, `dash`, `hallucination`, `paranoia`, `wealth`, `tnt`, `storm`, `blocks`

Uwaga: część eventów zmienia bloki w świecie (grób, tabliczki, netherrack z ogniem, klatka z lawą), więc na serwerze z budowlami graczy używaj pluginu świadomie.

## Komendy i uprawnienia

| Komenda | Uprawnienie | Opis |
| --- | --- | --- |
| `/herobrine force <event> [gracz]` | `herobrine.use` | Wymusza event, opcjonalnie na wskazanym graczu |
| `/hreload` | `herobrine.reload` | Przeładowuje config |

Oba uprawnienia domyślnie mają operatorzy.

## Konfiguracja

`config.yml`:

```yaml
herobrine:
  totem-enabled: false
  death: false
  death-timeout: 120
  tp-timeout: 20
```

- `tp-timeout` — co ile sekund losowany jest event.
- `death-timeout` — po ilu sekundach Herobrine wraca po śmierci, gdy totem jest aktywny.
- `totem-enabled` i `death` oraz sekcja `totem` ze współrzędnymi są zapisywane przez plugin — nie edytuj ich ręcznie, chyba że wiesz, co robisz.

## Licencja

MIT
