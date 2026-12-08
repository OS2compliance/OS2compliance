import ColumnOptions from "../grid-js-extension/column-options.js";
import {initSaveAsExcelButton} from "../excel-export/excel-export-init.js";

let dbsOversightService = new DBSOversightService();
document.addEventListener("DOMContentLoaded", function(event) {
    dbsOversightService.init();
});
function DBSOversightService() {

    this.init = () => {
        let self = this;

        const defaultClassName = {
            table: 'table table-striped',
            search: "form-control",
            header: "d-flex justify-content-end"
        };
        const tableDiv = document.getElementById("assetsDatatable");

        let gridConfig = {
            className: defaultClassName,
            search: {
                enabled: true,
                keyword: searchService.getSavedSearch(),
                server: {
                    url: (prev, keyword) => this.updateUrl(prev, `search=${keyword}`)
                },
                debounceTimeout: 1000
            },
            columns: [
                {
                    name: "id",
                    hidden: true,
                },
                {
                    name: "supplierId",
                    hidden: true,
                },
                {
                    name: "outstandingTaskId",
                    hidden: true,
                },
                {
                    name: "Navn",
                    formatter: (cell, row) => {
                        let assetId = row.cells[0].data;
                        return gridSectionLink(`${assetsUrl}${assetId}`, cell);
                    },
                    searchable: {
                        searchKey: 'name'
                    }
                },
                {
                    name: "Leverandør",
                    formatter: (cell, row) => {
                        let supplierId = row.cells[1].data;
                        return gridSectionLink(`${suppliersUrl}${supplierId}`, cell);
                    },
                    searchable: {
                        searchKey: 'supplier'
                    }
                },
                {
                    name: "Tilsynsform",
                    searchable: {
                        searchKey: 'supervisoryModels',
                        sortKey: 'supervisoryModel',
                        fieldId : 'supervisoryModelSelector'
                    }
                },
                {
                    name: "DBS",
                    sort: false,
                    formatter: (cell, row) => {
                        if (!cell) {
                            return '';
                        }
                        let html = '<ul>'

                        for (let i = 0; i < cell.length; i++) {
                            html += '<li>' + escapeHtml(cell[i].name) + '</li>'
                        }

                        html += '</ul>'
                        return gridjs.html(html);
                    },
                    searchable: {
                        searchKey: 'dbsAssetNames'
                    }
                },
                {
                    name: "Ansvarlig",
                    width: "250px",
                    formatter: (cell, row) => {
                        const assetId = row.cells[0]['data'];
                        const option = cell !== null ? `<option selected>${escapeHtml(cell)}</option>` : '';
                        const disabled = !superUser ? 'disabled="true"' : '';
                        return gridjs.html(
                            `<select class="form-control form-select choices__input" data-assetid="${assetId}" name="assets" id="responsibleSelect${assetId}" tabindex="-1" ${disabled}>` +
                            option +
                            `</select>`);
                    },
                    searchable: {
                        searchKey: 'oversightResponsible.name'
                    }
                },
                {
                    name: "Sidste tilsyn",
                    searchable: {
                        searchKey: 'lastInspection'
                    }
                },
                {
                    name: "Resultat",
                    width: "150px",
                    formatter: (cell, row) => {
                        let status = cell;
                        if (cell === "Grøn") {
                            status = [
                                '<div class="d-block badge bg-green" style="width: 60px">' + cell + '</div>'
                            ]
                        } else if (cell === "Gul") {
                            status = [
                                '<div class="d-block badge bg-yellow-500" style="width: 60px">' + cell + '</div>'
                            ]
                        } else if (cell === "Rød") {
                            status = [
                                '<div class="d-block badge bg-red" style="width: 60px">' + cell + '</div>'
                            ]
                        }
                        return gridjs.html(status, 'div');
                    },
                    searchable: {
                        searchKey: 'lastInspectionStatus',
                        fieldId : 'oversightResultSearchSelector'
                    }
                },
                {
                    id: 'lastInspectionSupervisionModel',
                    name: "Seneste tilsyns form",
                    searchable: {
                        searchKey: 'lastInspectionSupervisionModel',
                        fieldId: 'lastInspectionSupervisionModelSelector'
                    }
                },
                {
                    id: 'dataProcessingAgreementStatus',
                    name: "Databehandleraftale",
                    searchable: {
                        searchKey: 'dataProcessingAgreementStatus',
                        sortKey: 'dataProcessingAgreementStatusOrder',
                        fieldId: 'dataProcessingAgreementStatusSearchSelector'
                    }
                },
                {
                    id: 'dataProcessingAgreementDate',
                    name: "DBA-dato",
                    searchable: {
                        searchKey: 'dataProcessingAgreementDate',
                        sortKey: 'dataProcessingAgreementDateOrder'
                    }
                },
                {
                    id: 'dataProcessingAgreementLink',
                    name: "DBA-link",
                    formatter: (cell) => this.formatLink(cell),
                    searchable: {
                        searchKey: 'dataProcessingAgreementLink',
                        sortKey: 'dataProcessingAgreementLinkOrder'
                    }
                },
                {
                    name: "Ubehandlet tilsyn",
                    formatter: (cell, row) => {
                        let taskId = row.cells[2].data;
                        if (taskId == null) {
                            return "";
                        }
                        return gridSectionLink(`${tasksUrl}${taskId}`, cell);
                    },
                    searchable: {
                        searchKey: 'outstandingTask.createdAt'
                    }
                }
            ],
            server:{
                url: gridDBSOversightUrl,
                method: 'POST',
                headers: {
                    'X-CSRF-TOKEN': token
                },
                then: data => data.content.map(asset =>
                    [ asset.id, asset.supplierId, asset.outstandingId, asset.name, asset.supplier, asset.supervisoryModel, asset.dbsAssets, asset.oversightResponsible, asset.lastInspection, asset.lastInspectionStatus, asset.lastInspectionSupervisionModel, asset.dataProcessingAgreementStatus, asset.dataProcessingAgreementDate, asset.dataProcessingAgreementLink, asset.outstandingSince ],
                ),
                total: data => data.totalCount
            },
            language: {
                'search': {
                    'placeholder': 'Søg'
                },
                'pagination': {
                    'previous': 'Forrige',
                    'next': 'Næste',
                    'showing': 'Viser',
                    'results': 'aktiver',
                    'of': 'af',
                    'to': 'til',
                    'navigate': (page, pages) => `Side ${page} af ${pages}`,
                    'page': (page) => `Side ${page}`
                }
            }
        };
        const grid = new gridjs.Grid(gridConfig).render(tableDiv);
        // set state on grid
        grid.on('ready', function() {
            Array.from(document.querySelectorAll("[id^='responsibleSelect']")).map(select => select.id).forEach(elementId => {
                let userChoices = choiceService.initUserSelect(elementId, false);
                userChoices.passedElement.element.addEventListener('addItem', self.handleAddRemoveEvent, false);
                userChoices.passedElement.element.addEventListener('removeItem', self.handleAddRemoveEvent, false);
            });
            if (!document.getElementsByClassName("gridjs-currentPage")[0]) {
                document.getElementsByClassName("gridjs-pages")[0].children[1].click();
            }
        });
        searchService.initSearch(grid, gridConfig);

        const customGridFunctions = new CustomGridFunctions(grid, gridDBSOversightUrl, 'assetsDatatable');

        initSaveAsExcelButton(customGridFunctions, 'dbsOversight', 'dbs/oversight', 'DBS_tilsyn');

        new ColumnOptions(
            'assetsDatatable',
            grid,
            ['navn', 'allowedActions'],
            ['navn', 'leverandør', 'tilsynsform', 'ansvarlig', 'resultat', 'sidsteTilsyn', 'ubehandletTilsyn'],
            ['id', 'supplierId', 'outstandingTaskId'])
    }

    this.handleAddRemoveEvent = async (event) => {
        const assetId = event.target.dataset.assetid;
        let selected = event.target.selectedOptions;
        if (selected.length === 0) {
            deleteData(`/rest/assets/${assetId}/oversightresponsible`)
                .then(defaultResponseHandler)
                .catch(defaultErrorHandler);
            return;
        }
        const userUuid = selected[0].value;
        putData(`/rest/assets/${assetId}/oversightresponsible?userUuid=${userUuid}`, {})
            .then(defaultResponseHandler)
            .catch(defaultErrorHandler);
    }

    this.formatLink = (url) => {
        const trimmed = url?.trim();
        if (!trimmed) {
            return '';
        }

        const hasScheme = /^[a-z][a-z0-9+.-]*:/i.test(trimmed);
        if (hasScheme && !/^https?:\/\//i.test(trimmed)) {
            return '';
        }

        const link = document.getElementById('dataProcessingAgreementLinkTemplate').content.firstElementChild.cloneNode(true);
        link.href = hasScheme ? trimmed : `https://${trimmed}`;
        link.title = trimmed;
        return gridjs.html(link.outerHTML);
    }

    this.updateUrl = (prev, query) => {
        return prev + (prev.indexOf('?') >= 0 ? '&' : '?') + new URLSearchParams(query).toString();
    };

}
