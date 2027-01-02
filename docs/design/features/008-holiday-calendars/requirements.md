# F-008: Holiday calendars of the major financial centres, requirements

What the library's holiday calendars must do so that instruments in every major market settle and pay on the right days, and the source each rule follows. Label `quant::F-008`. It serves the markets of [constitution.md](../../system/constitution.md) section 4.2 (the user's decision, 2026-11-16, #61) and the rule "Conventions cited" of section 6. The design is in [design.md](design.md).

Status: Built. #101 built the calendars of Europe's other bond markets and of Israel, which F-002's catalogue needs (#35), with D-20 to D-26 and the Orthodox holidays of R-08. #63 built the years a calendar covers (R-06, R-07 and R-09, for the calendars that exist) and the shared rules (R-08); #64 built the European calendars of R-01 to R-04 (TARGET to Copenhagen); #65 built the Asia-Pacific ones (Tokyo to Mumbai) and the working weekend days of D-10; #66 built those of the Americas and Africa (Toronto to Johannesburg) and `BUS_252` over Brazil's (R-03). The task's steps are its child tasks: #63 (this design, the years a calendar covers and the shared rules), #64 (Europe), #65 (Asia-Pacific) and #66 (the Americas and Africa). Before #62 the library had four calendars: SIFMA US, the Federal Reserve, weekends only and none.

## The user's decisions (2026-11-16, recorded on #62)

- **D-1. The centres.** The calendars of the major financial centres, the ones that cover most bond and swap markets, checked against the business centres of the 2021 ISDA Definitions (R-01).
- **D-2. Brazil.** The national calendar of ANBIMA is added beside São Paulo's. Business/252 counts the business days of the national calendar.
- **D-3. The London Stock Exchange is London.** Its closures have been the bank holidays of England and Wales, the one-off days among them, so it is not a calendar of its own: its constant names London's calendar.
- **D-4. Beijing, Mumbai and Montreal** are added to the task's list.
- **D-5. The years a calendar covers.** Each calendar states the years it covers. A date outside them throws an exception that names the calendar, the year and the years covered; it is never answered without the holidays the calendar does not know. F-002's catalogue goes on past those years with weekends only, through a calendar type of its own that says so (`WeekendsBeyondCoverage`, Built, #97; the user's decision, 2026-12-28): the calendars here still refuse them. #90 looks at what can be known of the later years. This holds for the existing calendars too: SIFMA US, whose Good Friday comes from the Easter table of 1901 to 2199, throws outside those years, where it answered without Good Friday before. The Federal Reserve calendar has no Easter holiday and covers every year (D-9, which corrects the first reading of this decision).
- **D-6. How the task is worked.** One task, one branch, one squash commit; the steps are child tasks, worked across sessions.

From the first design review (2026-11-16, recorded on #62):
- **D-7. One-off days do not limit a calendar's years.** A table of each year's holidays (lunar, Islamic or Hindu dates, dates a government sets each year) limits the years a calendar covers. A record of past one-off closures (a jubilee, a state funeral, a day of mourning, an imperial event, an election day) does not, since no calendar knows future one-offs: London, NYSE and Johannesburg cover up to 2199, as SIFMA US does.
- **D-8. Tokyo's equinoxes.** Tokyo takes the Cabinet Office's published holidays for the years published, and after them the equinoxes of the National Astronomical Observatory of Japan's published approximation, documented as a projection. It covers up to 2099. (Corrected by D-11: the formula is not NAOJ's.)
- **D-9. The existing calendars' years.** Only SIFMA US takes the Easter table's 1901 to 2199. The Federal Reserve, weekends-only and none calendars cover every year `LocalDate` holds.

From the sources of the Asia-Pacific calendars (2026-11-17, recorded on #65):
- **D-10. Beijing's working weekend days.** The China interbank market is open on the weekend days the State Council makes working days (调休), so a calendar can name weekend dates that are business days. Beijing covers 2018 to 2027, from the State Council's notices; the interbank market's opening on those days is sourced for 2023 to 2026 and taken as its rule for the other years.
- **D-11. Tokyo's equinoxes (corrects D-8).** NAOJ does not publish the approximation formula; it is attributed to 『新こよみ便利帳』 (1991), a secondary attribution, and it agrees with NAOJ's computed equinoxes for every year from 1989 to 2099. From 2028 Tokyo computes the equinoxes with it, and its tests compare it with NAOJ's dates. Tokyo covers 1990 to 2099.
- **D-12. New Zealand's anniversary days.** Wellington closes on Wellington Anniversary Day and Auckland on Auckland Anniversary Day, each its own only.
- **D-13. Mumbai's Saturdays.** Every Saturday is a weekend day, as in the other calendars, though Mumbai's banks open on the first, third and fifth Saturdays.

From the sources of the calendars of the Americas and Africa (2026-11-18, recorded on #66):
- **D-14. São Paulo is B3's days, from 2022.** São Paulo is the Brazil national calendar with 24 December and the last weekday of the year, on which B3 has no session. It covers from 2022, since when B3 has been open on the São Paulo city and state holidays. The banks never closed on them, so as the financial market's calendar São Paulo would be Brazil's.
- **D-15. Toronto's regional days.** Toronto closes on Family Day and the Civic Holiday, as its exchanges, the Bank of Canada and its branches do, though Payments Canada's Lynx is open. Toronto and Montreal close on Remembrance Day, as Lynx does.
- **D-16. Montreal's 24 June follows the statute:** to 25 June when a Sunday, not moved when a Saturday. 2 January is a business day.
- **D-17. Johannesburg's 27 December.** When 25 December is a Sunday, the Act gives no extra day; the 27 December declared in 2011, 2016 and 2022 is a record of one-off days (D-7), not a rule.
- **D-18. The filtering wrappers around a group.** `startingIn`, `endingIn` and `exceptIn` around a `substituted` group keep the observed dates that fall in the years they keep, as design section 4 says: a group of 31 December started in 2023 keeps 2 January 2023, the substitute for Saturday 31 December 2022. A caller who wants a member kept by its own year wraps that member before grouping (the user's decision, 2026-11-18, from the branch review of #62).
- **D-19. Easter offsets.** `WesternHolidays.easter` refuses, with `IllegalArgumentException`, an offset outside -81 to 250 days, the range that keeps the holiday in its Easter's year in every year of the table (the earliest Easter of 1901 to 2199 is 23 March, the latest 25 April), so that no holiday is silently missing from a year (the user's decision, 2026-11-18, from the branch review of #62).

For the markets of F-002's catalogue (2027-01-01, recorded on #101), where the sources disagree on what a bank business day is:
- **D-20. Vienna closes on Good Friday,** as Paris does. It is no Austrian public holiday, and OeNB's page of bank holidays calls it a TARGET closing day and not a bank holiday; but OeNB's own account terms exclude it from the banking days, and Raiffeisen Bank International settles neither EUR nor most currencies on it.
- **D-21. Istanbul's half days are business days:** 28 October and the eves of Ramazan and Kurban, closed from 13:00. Lira payments and lira bonds settle in the morning and TLREF is published, though USD and EUR do not settle and the central bank publishes no rate. The Javadoc says so.
- **D-22. Tel Aviv's weekend is Saturday and Sunday,** in every year. The banking day of Directive 402, the payment system and the clearing of securities run Sunday to Friday; foreign exchange, the representative rates, SHIR and, since January 2026, exchange trading run Monday to Friday. Friday is a business day.
- **D-23. Budapest's working Saturdays are not business days.** Forint payments run on them; but the central bank says such a Saturday is no business day for a foreign-exchange order, it publishes no rate, and the exchange is shut. Beijing differs (D-10): its interbank market is open.

Chosen by the design:
- **D-24. Athens closes on TARGET's closing days.** Law 3336/2005 art. 11 makes Western Good Friday, Western Easter Monday and a 1 May whose holiday is moved "special holidays of interbank transactions" for every credit institution: the branches are open, and nothing is settled.
- **D-25. An exchange's own closures are not the banks'.** 31 December (Helsinki, Vienna, Prague, Warsaw, Budapest, Athens, Bucharest) and, in Athens, 24 December are exchange closings on which the banks are open. So are, in Tel Aviv, the eves of the holidays but Yom Kippur's, Memorial Day and the middle days of the festivals: the exchange does not trade on some of them, but Directive 402 s. 1 does not exclude them from the banks' business days, and the payment system and the exchange's own clearing run, for a short day on the eves.
- **D-26. Athens' moved 1 May is a record of one-off days** (D-7), not a rule, as Johannesburg's 27 December is (D-17): a minister decides each case. When 1 May was a Sunday or fell between Orthodox Holy Week and Easter Monday, in 2013, 2016, 2021, 2022 and 2024, the holiday was moved each time. So a later move is unknown until it is decided, and the calendar answers that day as a business day. The next is 2027, where 1 May is Holy Saturday: no decision had been found on 2027-01-01, and the exchange's list for 2027 has none. The Javadoc says so.

## Requirements

- **R-01. The calendars.** Each of these is a `Calendar`, with the business centre of the 2021 ISDA Definitions it stands for:

  | Calendar | ISDA centre | What its business days are |
  |----------|-------------|----------------------------|
  | TARGET | EUTA | TARGET2 (T2 since March 2023) settlement days |
  | London | GBLO | London bank business days (the bank holidays of England and Wales) |
  | Frankfurt | DEFR | Frankfurt bank business days |
  | Paris | FRPA | Paris bank business days |
  | Milan | ITMI | Milan bank business days |
  | Zurich | CHZU | Zurich bank business days |
  | Stockholm | SEST | Stockholm bank business days |
  | Oslo | NOOS | Oslo bank business days |
  | Copenhagen | DKCO | Copenhagen bank business days |
  | Tokyo | JPTO | Tokyo bank business days |
  | Sydney | AUSY | Sydney bank business days |
  | Wellington | NZWE | Wellington bank business days |
  | Auckland | NZAU | Auckland bank business days |
  | Hong Kong | HKHK | Hong Kong bank business days |
  | Singapore | SGSI | Singapore bank business days |
  | Seoul | KRSE | Seoul bank business days |
  | Beijing | CNBE | Beijing bank business days, the days the China interbank market is open |
  | Mumbai | INMU | Mumbai bank business days |
  | Toronto | CATO | Toronto bank business days |
  | Montreal | CAMO | Montreal bank business days |
  | New York Stock Exchange | (an exchange, beside USNY) | NYSE trading days |
  | Mexico City | MXMC | Mexico City bank business days |
  | São Paulo | BRSP | B3's session days (D-14); for BRSP as the financial market's business days, `BRAZIL` |
  | Brazil (national) | BRBD | Brazilian business days, ANBIMA's national holidays |
  | Johannesburg | ZAJO | Johannesburg bank business days |
  | Helsinki (#101) | FIHE | Helsinki bank business days |
  | Vienna (#101) | ATVI | Vienna bank business days, with Good Friday a holiday (D-20) |
  | Athens (#101) | GRAT | Athens bank business days, TARGET's closing days among its holidays (D-24) |
  | Warsaw (#101) | PLWA | Warsaw bank business days |
  | Prague (#101) | CZPR | Prague bank business days |
  | Budapest (#101) | HUBU | Budapest bank business days, without the working Saturdays (D-23) |
  | Bucharest (#101) | ROBU | Bucharest bank business days |
  | Istanbul (#101) | TRIS | Istanbul bank business days, the half days among them (D-21) |
  | Tel Aviv (#101) | ILTA | Tel Aviv bank business days from Monday to Friday (D-22) |

  A bank business day is the ISDA Definitions' "Business Day" for the centre: a day on which commercial banks are open for general business (including dealings in foreign exchange and foreign currency deposits) there. The sources of R-04 say which days those are.
- **R-02. Constants.** Each calendar has a constant in `Calendars`. `LONDON_STOCK_EXCHANGE` is the same object as `LONDON` (D-3).
- **R-03. Use with the rest of the library.** Each calendar works with `Calendars.join`, `JointCalendar` and `Bus252DayCount.withCalendar`, as any `Calendar` does. `DayCounts.BUS_252` counts the business days of the Brazil national calendar (D-2), where it counted weekdays only, for want of one.
- **R-04. Sources.** Each calendar's Javadoc cites its sources: the statute that makes the holidays, and the central bank's, exchange's or government's published holiday lists, with their dates or editions. A rule the code holds that a statute does not state (a bank closing on 24 December, say) cites the list that shows it.
- **R-05. Rules and tables.** A holiday that follows a rule (a fixed date, the nth weekday of a month, an offset from Easter, a weekend substitution) is a rule. A holiday that does not is a published table of dates, of one of two kinds. A table of each year's holidays (lunar, Islamic and Hindu holidays, holidays set each year by a government) covers the years it publishes. A record of one-off days (a jubilee, a state funeral, an election, an imperial event, a national day of mourning) lists the days published and does not limit the years covered (D-7). A table holds the dates its source publishes, as observed. Each table names its source, and a table of each year's holidays the years it covers.
- **R-06. The years covered.** Each calendar states the years it covers (`Calendar.getCoveredYears()`): those in which every one of its rules and tables holds, as its sources show. A calendar of rules alone with an Easter holiday covers up to 2199, the end of the Easter table and of the years for which Orthodox Easter is given, with or without a record of one-off days; one with a table of each year's holidays, up to the last year the table publishes, unless rules of its own source take over after it (Tokyo, D-8 and D-11). The first year is the first in which its sources give its rules or tables (TARGET, 1999). The existing calendars are the exception: they keep every year their rules answer for today, SIFMA US 1901 to 2199 and the rest every year (D-9), so that none is narrowed beyond D-5.
- **R-07. Outside the years covered.** `isHoliday` throws `YearNotCoveredException`, an `IllegalArgumentException`, for a date in a year the calendar does not cover. Its message names the calendar, the year and the years covered, and it carries the three. Every other method of `Calendar` that decides a business day (`isBusinessDay`, `nextBusinessDate`, `plusBusinessDays`, `moveForward` and the rest) throws it for the dates it looks at. A joint calendar covers the years that all of its calendars cover. A method that searches for a date (`Bus252DayCount.addYearFraction`) throws it only when the date it answers lies outside the years covered, not because its search looked past them. The existing calendars follow the same rule (D-5, D-9): `SIFMA_US` covers 1901 to 2199; `US_FEDERAL_RESERVE`, `WEEKENDS_ONLY` and `NONE`, having no Easter holiday or table, cover every year `LocalDate` holds.
- **R-08. Shared rules once.** Rules used by more than one calendar are written once, in `time.calendar` (the ways a holiday is made from a date, a weekday or another holiday, and the substitution of holidays that fall at a weekend) or `time.calendar.western` (Easter and the holidays set from it, and the fixed Christian and civil holidays of Western calendars) or `time.calendar.orthodox` (Orthodox Easter and the holidays set from it, #101), and not copied into each calendar.
- **R-09. Equality.** Two calendars are equal when they have the same weekend days, the same working weekend days (D-10), the same holidays and the same years covered.
- **R-10. Tests from the sources.** Each calendar's tests take their expected dates from its sources, not from the code: the published holiday lists of several past years, with the one-off days and the substitution of holidays that fall at a weekend, and the business days either side of them. Each test cites its source. A test shows the exception of R-07 at each end of the years covered.
- **R-11. Documented.** `architecture.md` lists the new packages, and `RELEASES.md` `## Unreleased` lists the new calendars and the changes of R-03 and R-07.
