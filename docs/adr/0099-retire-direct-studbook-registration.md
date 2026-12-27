# 0099. 国内種付の産駒の血統登録を繁殖成績からの登録に一本化する

- Status: Accepted
- Date: 2026-12-26
- Deciders: ptiringo

## Context（背景・課題）

[ADR-0092](0092-twin-live-foals-and-foal-slots.md) で、繁殖成績ごとに単子は 1 頭、双子は 2 頭までの登録枠を設けた。父母の ID と生年月日を申請者が指定する直接登録は、枠を消費せず同じ分娩から上限を超えて登録できた（#1075）。#989 で国内種付の産駒を繁殖成績から登録する API が揃った。

[JAIRS 登録規程](https://www.jairs.jp/contents/pdf/tourokukitei.pdf#page=2) 第 6 条第 1 号・第 8 条第 1 項第 1 号は、国内種付の内国産馬について父母の繁殖登録を前提に、母の繁殖登録証明書と種付証明書を求める。[登録規程実施基準](https://www.jairs.jp/contents/pdf/tourokukiteijisshikijyun.pdf#page=18) の様式第 3 号（雌の繁殖登録原簿）には産駒の血統登録番号を記入する。様式第 4 号の血統登録申込書に父母と生年月日の欄があることだけでは、繁殖記録から独立した手続があるとはいえない。

父母や生年月日から繁殖成績を逆引きする案も検討した。双子は父母と生年月日を共有し得るため、逆引きしても登録枠の管理は要る。直接登録を残すと、申請内容と繁殖記録の照合も必要になる。

## Decision（決定）

国内種付の産駒は `POST /api/worlds/{worldId}/bloodHorses:registerFoal` で登録する。繁殖成績を特定するために `breedingResultId` を使うのはこのシステムの設計判断である。種付と繁殖登録から父母を、分娩結果から生年月日を確定し、`BloodHorse.create` は登録枠を必須とする。父母の性別、DNA 親子判定、品種・毛色の検証も引き続き行う。

`POST /api/worlds/{worldId}/bloodHorses` と `RegisterInStudBookUseCase` を廃止する。持込馬（`:registerBroughtIn`）、輸入馬（`:registerImported`）、先行原簿に登録済みの馬の移行（`:registerCarriedOver`）の用途は変えない。

## Consequences（結果・影響）

- 破壊的変更となる。一覧取得の GET は残るため、旧 POST には 405 が返る。呼び出し側は父母の ID・生年月日の指定を繁殖成績 ID に置き換える。
- 旧経路で登録済みの馬は `bredFrom = null` のまま復元する。過去の登録を推測で枠に割り当てないため、既存馬は枠の集計に含まれない。
- 分娩結果が生産なら、繁殖成績報告書の提出前でも登録できる。[2026 年の定期登録審査案内](https://www.jairs.jp/contents/archives/2026/2026-027-01.pdf#page=1) では提出された報告書を基に申込書を作る。提出済みを登録の前提とするかは [#1171](https://github.com/ptiringo/toy-box/issues/1171) で検討し、[ADR-0100](0100-foal-registration-independent-of-breeding-report.md) で提出済みを要求しないと決めた。
