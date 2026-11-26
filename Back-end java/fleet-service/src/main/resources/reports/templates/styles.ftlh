<style>
    @page {
        size: A4;
        margin: 22mm 15mm 20mm 15mm;
        @top-right {
            content: "FPV Fleet";
            font-family: "DejaVu Sans";
            font-size: 8pt;
            color: #777777;
        }
        @bottom-center {
            content: "Сторінка " counter(page) " з " counter(pages);
            font-family: "DejaVu Sans";
            font-size: 8pt;
            color: #777777;
        }
    }
    body {
        font-family: "DejaVu Sans";
        font-size: 9.5pt;
        color: #1d2433;
    }
    h1 {
        font-size: 16pt;
        margin: 0 0 4mm 0;
    }
    .meta {
        width: 100%;
        margin-bottom: 6mm;
    }
    .meta td {
        padding: 1mm 0;
        vertical-align: top;
    }
    .label {
        color: #5b6475;
        width: 35mm;
    }
    table.lines {
        width: 100%;
        border-collapse: collapse;
        -fs-table-paginate: paginate;
    }
    table.lines thead {
        display: table-header-group;
    }
    table.lines th {
        background-color: #1d2433;
        color: #ffffff;
        font-weight: bold;
        text-align: left;
        padding: 2mm;
    }
    table.lines td {
        border-bottom: 0.3mm solid #d5dae3;
        padding: 1.6mm 2mm;
    }
    table.lines tr {
        page-break-inside: avoid;
    }
    .num,
    table.lines th.num {
        text-align: right;
        white-space: nowrap;
    }
    .totals {
        width: 95mm;
        margin: 6mm 0 0 auto;
        border-collapse: collapse;
    }
    .totals td {
        padding: 1.2mm 2mm;
    }
    .totals .grand td {
        font-weight: bold;
        font-size: 11pt;
        border-top: 0.5mm solid #1d2433;
    }
    .note {
        margin-top: 8mm;
        color: #5b6475;
        font-size: 8pt;
    }
</style>
