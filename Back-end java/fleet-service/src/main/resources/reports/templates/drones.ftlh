<!DOCTYPE html>
<html lang="uk">
<head>
    <meta charset="UTF-8"/>
    <title>${doc.title}</title>
    <#include "styles.ftlh">
</head>
<body>
<h1>${doc.title}</h1>
<table class="meta">
    <tr><td class="label">Сформовано</td><td>${doc.generatedAt} (${doc.timeZone})</td></tr>
    <tr><td class="label">Усього дронів</td><td>${doc.total}</td></tr>
</table>
<table class="lines">
    <thead>
    <tr>
        <th>№</th>
        <th>ID</th>
        <th>Назва</th>
        <th>Рама</th>
        <th>Пілот</th>
        <th>Створив</th>
        <th>Створено</th>
    </tr>
    </thead>
    <tbody>
    <#list doc.rows as row>
        <tr>
            <td>${row.number}</td>
            <td>${row.id}</td>
            <td>${row.name}</td>
            <td>${row.frameSize}</td>
            <td>${row.pilot}</td>
            <td>${row.createdBy}</td>
            <td>${row.createdAt}</td>
        </tr>
    </#list>
    </tbody>
</table>
</body>
</html>
