<!DOCTYPE html>
<html lang="uk">
<head>
    <meta charset="UTF-8"/>
    <title>${doc.title}</title>
    <#include "styles.ftlh">
</head>
<body>
<h1>${doc.title} № ${doc.number}</h1>
<table class="meta">
    <tr><td class="label">Пілот</td><td>${doc.pilotName}</td></tr>
    <tr><td class="label">Email</td><td>${doc.pilotEmail}</td></tr>
    <tr><td class="label">Період</td><td>${doc.period}</td></tr>
    <tr><td class="label">Сформовано</td><td>${doc.issuedAt} (${doc.timeZone})</td></tr>
    <tr><td class="label">Тариф</td><td>${doc.rate}</td></tr>
</table>
<table class="lines">
    <thead>
    <tr>
        <th>№</th>
        <th>Дата і час</th>
        <th>Дрон</th>
        <th>Середовище</th>
        <th class="num">Хвилин</th>
        <th class="num">Сума</th>
    </tr>
    </thead>
    <tbody>
    <#list doc.lines as line>
        <tr>
            <td>${line.number}</td>
            <td>${line.date}</td>
            <td>${line.drone}</td>
            <td>${line.environment}</td>
            <td class="num">${line.minutes}</td>
            <td class="num">${line.amount}</td>
        </tr>
    <#else>
        <tr><td colspan="6">За цей період польотів немає</td></tr>
    </#list>
    </tbody>
</table>
<table class="totals">
    <tr><td>Польотів</td><td class="num">${doc.totalFlights}</td></tr>
    <tr><td>Хвилин</td><td class="num">${doc.totalMinutes}</td></tr>
    <tr><td>Разом</td><td class="num">${doc.subtotal}</td></tr>
    <tr><td>${doc.discountLabel}</td><td class="num">${doc.discount}</td></tr>
    <tr class="grand"><td>До сплати</td><td class="num">${doc.total}</td></tr>
</table>
<p class="note">Час польотів наведено в часовому поясі ${doc.timeZone}. Документ сформовано автоматично.</p>
</body>
</html>
