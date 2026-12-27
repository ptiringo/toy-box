# 0100. 産駒の血統登録に繁殖成績報告書の提出済みを要求しない

- Status: Accepted
- Date: 2026-12-27
- Deciders: ptiringo

## Context（背景・課題）

[ADR-0099](0099-retire-direct-studbook-registration.md) で国内種付の産駒登録を繁殖成績からの登録に一本化した。分娩結果の記録と、種雌馬の所有者が繁殖成績報告書を提出する手続は別々に行える。血統登録の時点で後者も済んでいる必要があるかを検討した（[#1171](https://github.com/ptiringo/toy-box/issues/1171)）。

[JAIRS 登録規程第25条（p.7）](https://www.jairs.jp/contents/pdf/tourokukitei.pdf#page=7) は、繁殖登録を受けた種雌馬の所有者に毎年5月31日までの報告を義務付ける。成績が未確定で期限内に提出できない場合は、確定後速やかに提出する。例えば6月に分娩してすぐ提出した場合、5月31日は過ぎていても、それだけで違反とはいえない。

[第8条第1項第1号・第4号（pp.2–3）](https://www.jairs.jp/contents/pdf/tourokukitei.pdf#page=2) の添付書類と[第15条（pp.4–5）](https://www.jairs.jp/contents/pdf/tourokukitei.pdf#page=4) の登録要件に、国内種付・持込馬ともに報告書提出済みという条件はない。第8条第2項により、必要に応じて追加書類を求めることはできる。

[第29条第2項（p.8）](https://www.jairs.jp/contents/pdf/tourokukitei.pdf#page=8) は第25条違反者の申込みを拒否できると定めており、判断には裁量がある。産駒の所有者が申込みを行うため、報告義務者と申込者が異なる場合もある。[登録規程実施基準の様式第4号（p.20）](https://www.jairs.jp/contents/pdf/tourokukiteijisshikijyun.pdf#page=20) でも申込者と母馬所有者は別欄である。提出日の有無だけで一律に拒否すると、期限前の未提出まで拒否してしまう。

## Decision（決定）

国内種付の `registerFoal` と持込馬の `registerBroughtInFoal` は、分娩結果が生産（`LiveFoal`）であることを要求する。繁殖成績報告書の提出日（`reportSubmittedOn`）と5月31日の超過有無（`reportSubmittedLate`）は登録可否の判定に使わない。登録枠と個体の審査に関する従来の条件は維持する。

replay では[血統登録のながれ](https://www.jairs.jp/contents/pdf/kettou_nagare.pdf)と[2026年定期登録審査の案内（p.1）](https://www.jairs.jp/contents/archives/2026/2026-027-01.pdf#page=1)に沿い、分娩結果を記録し、報告書を提出してから産駒を登録する。JAIRS は提出された報告書に基づいて血統登録申込書を作成する。この通常の手順を登録の必須条件にすることは避ける。

## Consequences（結果・影響）

- 未提出でも他の要件を満たせば産駒を登録できる。登録後も報告義務は残り、後から提出しても消費済みの登録枠は戻らない。
- 双子の場合も報告書は繁殖成績ごとに1回提出する。産駒がいない年も報告する（[様式第14号、pp.39–40](https://www.jairs.jp/contents/pdf/tourokukiteijisshikijyun.pdf#page=39)）。
- 報告義務違反の認定と申込者に対する登録拒否の判断は [#1173](https://github.com/ptiringo/toy-box/issues/1173) で扱う。
