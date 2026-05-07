(function () {
    const page = document.body.dataset.page;
    const message = document.getElementById("message");

    const state = {
        templates: [],
        publishedAgents: [],
        tools: [],
        templateDraft: null
    };

    const templateExample = {
        name: "文章摘要工作流",
        description: "两步文章摘要模板",
        outputSpec: "Markdown 摘要",
        maxStepsPerAgent: 3,
        steps: [
            {
                stepOrder: 1,
                agentName: "提取 Agent",
                instruction: "从用户输入中提取关键事实。",
                modelName: "qwen-plus",
                expectedOutput: "关键事实",
                allowedToolKeys: ["builtin.observationTool"],
                requiredToolKeys: [],
                toolChoicePolicy: "AUTO",
                outputContractJson: ""
            },
            {
                stepOrder: 2,
                agentName: "摘要 Agent",
                instruction: "写出简洁的 Markdown 摘要。",
                modelName: "qwen-plus",
                expectedOutput: "Markdown 摘要",
                allowedToolKeys: ["builtin.markdownTool", "builtin.terminateTool"],
                requiredToolKeys: ["builtin.terminateTool"],
                toolChoicePolicy: "TERMINATE_REQUIRED",
                outputContractJson: ""
            }
        ]
    };

    const runExamples = {
        "writing.articleSummary": {
            input: "请总结这段文字：AgentWorkStation 是一个学习版 Func-Agent 工作站，用模板、发布工具、执行上下文和执行记录帮助理解 Agent 工程化。",
            inputParams: {
                article: "AgentWorkStation 是一个学习版 Func-Agent 工作站，用模板、发布工具、执行上下文和执行记录帮助理解 Agent 工程化。",
                language: "zh-CN"
            }
        },
        "math.calcAnalysis": {
            input: "请计算 (12 + 8) * 3 / 5，并说明计算过程。",
            inputParams: {
                expression: "(12 + 8) * 3 / 5",
                question: "请说明计算过程"
            }
        },
        "demo.parentCalcReporter": {
            input: "请调用 math.calcAnalysis 精确计算 7 * (8 + 2)，然后汇报结果。",
            inputParams: {
                expression: "7 * (8 + 2)"
            }
        }
    };

    function showMessage(text, isError) {
        if (!message) return;
        message.textContent = text;
        message.classList.toggle("error", Boolean(isError));
        message.classList.remove("hidden");
    }

    function clearMessage() {
        if (message) message.classList.add("hidden");
    }

    async function api(path, options) {
        const response = await fetch(path, {
            headers: { "Content-Type": "application/json" },
            ...options
        });
        const text = await response.text();
        const body = text ? JSON.parse(text) : null;
        if (!response.ok) {
            throw new Error(body && body.message ? body.message : response.statusText);
        }
        return body;
    }

    function fmtDate(value) {
        return value ? new Date(value).toLocaleString() : "";
    }

    function pretty(value) {
        if (value === null || value === undefined || value === "") return "";
        if (typeof value === "string") {
            try {
                return JSON.stringify(JSON.parse(value), null, 2);
            } catch (ignore) {
                return value;
            }
        }
        return JSON.stringify(value, null, 2);
    }

    function html(text) {
        return String(text ?? "")
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;");
    }

    function statusBadge(status) {
        const ok = ["COMPLETED", true, "true", "ENABLED"].includes(status);
        const bad = ["FAILED", "CANCELLED", false, "false", "DISABLED"].includes(status);
        const cls = ok ? "ok" : bad ? "bad" : "pending";
        return `<span class="badge ${cls}">${html(statusLabel(status))}</span>`;
    }

    function statusLabel(status) {
        const labels = {
            COMPLETED: "已完成",
            FAILED: "失败",
            CANCELLED: "已取消",
            RUNNING: "运行中",
            PENDING: "等待中",
            ENABLED: "启用",
            DISABLED: "禁用",
            terminable: "可终止"
        };
        return status === true || status === "true" ? "启用" : status === false || status === "false" ? "禁用" : labels[status] || status;
    }

    function pathPart(indexFromEnd) {
        const parts = location.pathname.split("/").filter(Boolean);
        return parts[parts.length - indexFromEnd];
    }

    function countBy(items, predicate) {
        return items.filter(predicate).length;
    }

    function copyButton(value, label) {
        return `<button class="ghost compact" type="button" data-copy="${html(value)}">${html(label || "复制")}</button>`;
    }

    function wireCopyButtons(root) {
        root.querySelectorAll("[data-copy]").forEach(button => {
            button.addEventListener("click", async () => {
                try {
                    await navigator.clipboard.writeText(button.dataset.copy);
                    button.textContent = "已复制";
                    setTimeout(() => button.textContent = "复制", 900);
                } catch (ignore) {
                    showMessage("当前浏览器不支持自动复制。", true);
                }
            });
        });
    }

    function saveRecentRun(run) {
        const value = {
            runId: run.runId,
            status: run.status,
            finalResult: run.finalResult,
            createdAt: new Date().toISOString()
        };
        const items = JSON.parse(localStorage.getItem("agentWorkStationRecentRuns") || "[]");
        const next = [value, ...items.filter(item => item.runId !== value.runId)].slice(0, 8);
        localStorage.setItem("agentWorkStationRecentRuns", JSON.stringify(next));
    }

    function recentRuns() {
        return JSON.parse(localStorage.getItem("agentWorkStationRecentRuns") || "[]");
    }

    async function initHome() {
        const [templates, agents, tools] = await Promise.all([
            api("/api/templates"),
            api("/api/published-agents"),
            api("/api/tools")
        ]);
        const enabledAgents = countBy(agents, agent => agent.enabled);
        const homeStats = document.getElementById("homeStats");
        homeStats.innerHTML = `
            ${statCard("模板", templates.length, "Func-Agent 定义")}
            ${statCard("发布工具", agents.length, `${enabledAgents} 个已启用`)}
            ${statCard("内置工具", tools.length, "白名单可选项")}
            ${statCard("最近执行", recentRuns().length, "保存在本机浏览器")}
        `;

        const homeTools = document.getElementById("homeTools");
        homeTools.innerHTML = tools.map(tool => `
            <li>
                <code>${html(tool.toolKey)}</code>
                <span>${html(tool.description)}</span>
                ${tool.terminable ? statusBadge("terminable") : ""}
            </li>
        `).join("");

        renderRecentRuns(document.getElementById("homeRecentRuns"));
    }

    function statCard(label, value, caption) {
        return `
            <article class="stat-card">
                <span>${html(label)}</span>
                <strong>${html(value)}</strong>
                <small>${html(caption)}</small>
            </article>
        `;
    }

    async function loadTemplatesList() {
        state.templates = await api("/api/templates");
        renderTemplateSummary();
        renderTemplatesTable();
        ["templateSearch", "templateStepFilter"].forEach(id => {
            const input = document.getElementById(id);
            if (input) input.addEventListener("input", renderTemplatesTable);
        });
    }

    function renderTemplateSummary() {
        const totalSteps = state.templates.reduce((sum, template) => sum + Number(template.stepCount || 0), 0);
        const box = document.getElementById("templatesSummary");
        if (!box) return;
        box.innerHTML = `
            ${statCard("模板总数", state.templates.length, "当前可发布定义")}
            ${statCard("步骤总数", totalSteps, "所有模板合计")}
            ${statCard("平均步骤", state.templates.length ? (totalSteps / state.templates.length).toFixed(1) : "0", "每个模板")}
        `;
    }

    function renderTemplatesTable() {
        const body = document.getElementById("templatesBody");
        const search = (document.getElementById("templateSearch")?.value || "").trim().toLowerCase();
        const stepFilter = document.getElementById("templateStepFilter")?.value || "all";
        const templates = state.templates.filter(template => {
            const text = `${template.name} ${template.description || ""} ${template.id}`.toLowerCase();
            const matchSearch = !search || text.includes(search);
            const stepCount = Number(template.stepCount || 0);
            const matchSteps = stepFilter === "all"
                || (stepFilter === "single" && stepCount === 1)
                || (stepFilter === "multi" && stepCount > 1);
            return matchSearch && matchSteps;
        });

        if (!templates.length) {
            body.innerHTML = `<tr><td colspan="5" class="empty-cell">没有匹配的模板。</td></tr>`;
            return;
        }

        body.innerHTML = templates.map(t => `
            <tr>
                <td>
                    <strong>${html(t.name)}</strong>
                    <small class="muted block">${html(t.id)}</small>
                </td>
                <td>${html(t.description || "")}</td>
                <td>${html(t.stepCount)}</td>
                <td>${html(fmtDate(t.createdAt))}</td>
                <td>
                    <div class="row-actions">
                        <a class="button compact" href="/templates/${t.id}">查看</a>
                        <a class="button compact" href="/published-agents/new?templateId=${encodeURIComponent(t.id)}">发布</a>
                        ${copyButton(t.id)}
                        <button class="danger compact" data-delete-template="${t.id}" type="button">删除</button>
                    </div>
                </td>
            </tr>
        `).join("");
        wireCopyButtons(body);
        body.querySelectorAll("[data-delete-template]").forEach(button => {
            button.addEventListener("click", async () => {
                if (!confirm("确认删除这个模板？已发布工具不会自动删除，但执行时可能找不到模板。")) return;
                try {
                    await api(`/api/templates/${button.dataset.deleteTemplate}`, { method: "DELETE" });
                    showMessage("模板已删除。");
                    await loadTemplatesList();
                } catch (error) {
                    showMessage(error.message, true);
                }
            });
        });
    }

    async function initTemplateNew() {
        state.tools = await api("/api/tools");
        state.templateDraft = structuredClone(templateExample);
        bindTemplateDraftFields();
        renderStepEditor();
        syncTemplateJson();

        document.getElementById("addStep").addEventListener("click", () => {
            state.templateDraft.steps.push({
                stepOrder: state.templateDraft.steps.length + 1,
                agentName: "新建 Agent",
                instruction: "",
                modelName: "qwen-plus",
                expectedOutput: "",
                allowedToolKeys: ["builtin.observationTool"],
                requiredToolKeys: [],
                toolChoicePolicy: "AUTO",
                outputContractJson: ""
            });
            renderStepEditor();
            syncTemplateJson();
        });

        document.getElementById("fillTemplateExample").addEventListener("click", () => {
            state.templateDraft = structuredClone(templateExample);
            renderTemplateDraftFields();
            renderStepEditor();
            syncTemplateJson();
        });

        document.getElementById("loadJsonIntoForm").addEventListener("click", () => {
            try {
                state.templateDraft = normalizeTemplate(JSON.parse(document.getElementById("templateJson").value));
                renderTemplateDraftFields();
                renderStepEditor();
                syncTemplateJson();
                showMessage("已从 JSON 刷新表单。");
            } catch (error) {
                showMessage("模板 JSON 不合法：" + error.message, true);
            }
        });

        document.getElementById("templateForm").addEventListener("submit", async event => {
            event.preventDefault();
            clearMessage();
            try {
                const payload = collectTemplateDraft();
                await api("/api/templates", { method: "POST", body: JSON.stringify(payload) });
                location.href = "/templates";
            } catch (error) {
                showMessage(error.message, true);
            }
        });
    }

    function normalizeTemplate(template) {
        return {
            name: template.name || "",
            description: template.description || "",
            outputSpec: template.outputSpec || "",
            maxStepsPerAgent: template.maxStepsPerAgent || 3,
            steps: Array.isArray(template.steps) ? template.steps.map((step, index) => ({
                stepOrder: step.stepOrder || index + 1,
                agentName: step.agentName || "",
                instruction: step.instruction || "",
                modelName: step.modelName || "qwen-plus",
                expectedOutput: step.expectedOutput || "",
                allowedToolKeys: Array.isArray(step.allowedToolKeys) ? step.allowedToolKeys : [],
                requiredToolKeys: Array.isArray(step.requiredToolKeys) ? step.requiredToolKeys : [],
                toolChoicePolicy: step.toolChoicePolicy || "AUTO",
                outputContractJson: step.outputContractJson || ""
            })) : []
        };
    }

    function bindTemplateDraftFields() {
        renderTemplateDraftFields();
        ["templateNameInput", "templateDescriptionInput", "templateOutputSpecInput", "templateMaxStepsInput"].forEach(id => {
            document.getElementById(id).addEventListener("input", () => {
                state.templateDraft.name = document.getElementById("templateNameInput").value;
                state.templateDraft.description = document.getElementById("templateDescriptionInput").value;
                state.templateDraft.outputSpec = document.getElementById("templateOutputSpecInput").value;
                state.templateDraft.maxStepsPerAgent = Number(document.getElementById("templateMaxStepsInput").value || 3);
                syncTemplateJson();
            });
        });
    }

    function renderTemplateDraftFields() {
        document.getElementById("templateNameInput").value = state.templateDraft.name || "";
        document.getElementById("templateDescriptionInput").value = state.templateDraft.description || "";
        document.getElementById("templateOutputSpecInput").value = state.templateDraft.outputSpec || "";
        document.getElementById("templateMaxStepsInput").value = state.templateDraft.maxStepsPerAgent || 3;
    }

    function renderStepEditor() {
        const editor = document.getElementById("stepsEditor");
        editor.innerHTML = state.templateDraft.steps.map((step, index) => `
            <article class="step-editor" data-step-index="${index}">
                <div class="step-editor-head">
                    <strong>步骤 ${html(step.stepOrder || index + 1)}</strong>
                    <button class="danger compact" type="button" data-remove-step="${index}">删除</button>
                </div>
                <div class="form-grid compact-grid">
                    <label>stepOrder
                        <input type="number" min="1" data-step-field="stepOrder" value="${html(step.stepOrder || index + 1)}">
                    </label>
                    <label>agentName
                        <input data-step-field="agentName" value="${html(step.agentName || "")}" placeholder="摘要 Agent">
                    </label>
                    <label>modelName
                        <input data-step-field="modelName" value="${html(step.modelName || "qwen-plus")}">
                    </label>
                    <label>expectedOutput
                        <input data-step-field="expectedOutput" value="${html(step.expectedOutput || "")}">
                    </label>
                    <label>toolChoicePolicy
                        <select data-step-field="toolChoicePolicy">
                            ${["AUTO", "REQUIRED_ANY", "REQUIRED_ALL", "FORBIDDEN", "TERMINATE_REQUIRED"].map(policy => `
                                <option value="${policy}" ${policy === (step.toolChoicePolicy || "AUTO") ? "selected" : ""}>${policy}</option>
                            `).join("")}
                        </select>
                    </label>
                    <label class="wide">instruction
                        <textarea class="code-input mini" data-step-field="instruction">${html(step.instruction || "")}</textarea>
                    </label>
                    <label class="wide">outputContractJson
                        <textarea class="code-input mini" data-step-field="outputContractJson">${html(step.outputContractJson || "")}</textarea>
                    </label>
                    <div class="wide">
                        <span class="label-title">allowedToolKeys</span>
                        <div class="tool-checks">
                            ${state.tools.map(tool => `
                                <label class="check-row">
                                    <input type="checkbox" value="${html(tool.toolKey)}" data-tool-check ${step.allowedToolKeys.includes(tool.toolKey) ? "checked" : ""}>
                                    <span><code>${html(tool.toolKey)}</code><small>${html(tool.description)}</small></span>
                                </label>
                            `).join("")}
                        </div>
                    </div>
                    <div class="wide">
                        <span class="label-title">requiredToolKeys</span>
                        <div class="tool-checks">
                            ${state.tools.map(tool => `
                                <label class="check-row">
                                    <input type="checkbox" value="${html(tool.toolKey)}" data-required-tool-check ${(step.requiredToolKeys || []).includes(tool.toolKey) ? "checked" : ""}>
                                    <span><code>${html(tool.toolKey)}</code><small>${html(tool.description)}</small></span>
                                </label>
                            `).join("")}
                        </div>
                    </div>
                </div>
            </article>
        `).join("");

        editor.querySelectorAll("[data-step-field]").forEach(input => {
            input.addEventListener("input", updateStepDraftFromDom);
        });
        editor.querySelectorAll("[data-tool-check]").forEach(input => {
            input.addEventListener("change", updateStepDraftFromDom);
        });
        editor.querySelectorAll("[data-required-tool-check]").forEach(input => {
            input.addEventListener("change", updateStepDraftFromDom);
        });
        editor.querySelectorAll("[data-remove-step]").forEach(button => {
            button.addEventListener("click", () => {
                state.templateDraft.steps.splice(Number(button.dataset.removeStep), 1);
                renderStepEditor();
                syncTemplateJson();
            });
        });
    }

    function updateStepDraftFromDom() {
        state.templateDraft.steps = Array.from(document.querySelectorAll("[data-step-index]")).map((card, index) => {
            const get = field => card.querySelector(`[data-step-field="${field}"]`)?.value || "";
            return {
                stepOrder: Number(get("stepOrder") || index + 1),
                agentName: get("agentName"),
                instruction: get("instruction"),
                modelName: get("modelName"),
                expectedOutput: get("expectedOutput"),
                allowedToolKeys: Array.from(card.querySelectorAll("[data-tool-check]:checked")).map(input => input.value),
                requiredToolKeys: Array.from(card.querySelectorAll("[data-required-tool-check]:checked")).map(input => input.value),
                toolChoicePolicy: get("toolChoicePolicy") || "AUTO",
                outputContractJson: get("outputContractJson")
            };
        });
        syncTemplateJson();
    }

    function collectTemplateDraft() {
        updateStepDraftFromDom();
        state.templateDraft.name = document.getElementById("templateNameInput").value;
        state.templateDraft.description = document.getElementById("templateDescriptionInput").value;
        state.templateDraft.outputSpec = document.getElementById("templateOutputSpecInput").value;
        state.templateDraft.maxStepsPerAgent = Number(document.getElementById("templateMaxStepsInput").value || 3);
        return normalizeTemplate(state.templateDraft);
    }

    function syncTemplateJson() {
        document.getElementById("templateJson").value = JSON.stringify(normalizeTemplate(state.templateDraft), null, 2);
    }

    async function loadTemplateDetail() {
        const id = pathPart(1);
        const template = await api(`/api/templates/${id}`);
        document.getElementById("templateName").textContent = template.name;
        document.getElementById("templateDescription").textContent = template.description || "";
        document.getElementById("templateActions").innerHTML = `
            <a class="button primary" href="/published-agents/new?templateId=${encodeURIComponent(template.id)}">发布为工具</a>
            ${copyButton(template.id, "复制 ID")}
            <a class="button" href="/templates">返回列表</a>
        `;
        wireCopyButtons(document.getElementById("templateActions"));
        document.getElementById("templateStats").innerHTML = `
            ${statCard("步骤", template.steps.length, "按 stepOrder 执行")}
            ${statCard("最大轮次", template.maxStepsPerAgent, "每个 Agent")}
            ${statCard("工具白名单", new Set(template.steps.flatMap(step => step.allowedToolKeys || [])).size, "模板内使用")}
        `;
        document.getElementById("templateMeta").innerHTML = `
            <dt>ID</dt><dd>${html(template.id)}</dd>
            <dt>输出要求</dt><dd>${html(template.outputSpec || "")}</dd>
            <dt>创建时间</dt><dd>${html(fmtDate(template.createdAt))}</dd>
            <dt>更新时间</dt><dd>${html(fmtDate(template.updatedAt))}</dd>
        `;
        document.getElementById("templateSteps").innerHTML = template.steps.map(step => `
            <article class="record step">
                <h2>步骤 ${html(step.stepOrder)} · ${html(step.agentName)}</h2>
                <p>${html(step.instruction)}</p>
                <dl class="details">
                    <dt>modelName</dt><dd>${html(step.modelName || "")}</dd>
                    <dt>expectedOutput</dt><dd>${html(step.expectedOutput || "")}</dd>
                    <dt>allowedToolKeys</dt><dd><div class="tag-list">${(step.allowedToolKeys || []).map(key => `<code>${html(key)}</code>`).join("")}</div></dd>
                    <dt>requiredToolKeys</dt><dd><div class="tag-list">${(step.requiredToolKeys || []).map(key => `<code>${html(key)}</code>`).join("")}</div></dd>
                    <dt>toolChoicePolicy</dt><dd>${html(step.toolChoicePolicy || "AUTO")}</dd>
                    <dt>outputContractJson</dt><dd><pre>${html(pretty(step.outputContractJson || ""))}</pre></dd>
                </dl>
            </article>
        `).join("");
    }

    async function loadPublishedList() {
        state.publishedAgents = await api("/api/published-agents");
        state.templates = await api("/api/templates");
        renderPublishedSummary();
        renderPublishedTable();
        ["publishedSearch", "publishedStatus"].forEach(id => {
            document.getElementById(id)?.addEventListener("input", renderPublishedTable);
        });
    }

    function renderPublishedSummary() {
        const box = document.getElementById("publishedSummary");
        if (!box) return;
        box.innerHTML = `
            ${statCard("发布工具", state.publishedAgents.length, "serviceGroup + toolName")}
            ${statCard("已启用", countBy(state.publishedAgents, agent => agent.enabled), "可执行入口")}
            ${statCard("已禁用", countBy(state.publishedAgents, agent => !agent.enabled), "不会被执行")}
        `;
    }

    function templateNameById(id) {
        return state.templates.find(template => template.id === id)?.name || id;
    }

    function renderPublishedTable() {
        const body = document.getElementById("publishedBody");
        const search = (document.getElementById("publishedSearch")?.value || "").trim().toLowerCase();
        const status = document.getElementById("publishedStatus")?.value || "all";
        const agents = state.publishedAgents.filter(agent => {
            const text = `${agent.serviceGroup}.${agent.toolName} ${agent.description || ""} ${agent.templateId}`.toLowerCase();
            const matchSearch = !search || text.includes(search);
            const matchStatus = status === "all"
                || (status === "enabled" && agent.enabled)
                || (status === "disabled" && !agent.enabled);
            return matchSearch && matchStatus;
        });

        if (!agents.length) {
            body.innerHTML = `<tr><td colspan="6" class="empty-cell">没有匹配的发布工具。</td></tr>`;
            return;
        }

        body.innerHTML = agents.map(agent => `
            <tr>
                <td><code>${html(agent.serviceGroup)}.${html(agent.toolName)}</code></td>
                <td>
                    ${html(templateNameById(agent.templateId))}
                    <small class="muted block">${html(agent.templateId)}</small>
                </td>
                <td>${html(agent.description || "")}</td>
                <td>${statusBadge(agent.enabled)}</td>
                <td><pre class="inline-code">${html(pretty(agent.parameterSchemaJson || "{}"))}</pre></td>
                <td>
                    <div class="row-actions">
                        <a class="button compact" href="/runs/new?tool=${encodeURIComponent(`${agent.serviceGroup}.${agent.toolName}`)}">执行</a>
                        <button class="compact" data-toggle-agent="${agent.id}" data-enabled="${agent.enabled}" type="button">${agent.enabled ? "禁用" : "启用"}</button>
                        ${copyButton(`${agent.serviceGroup}.${agent.toolName}`)}
                        <button class="danger compact" data-delete-agent="${agent.id}" type="button">删除</button>
                    </div>
                </td>
            </tr>
        `).join("");
        wireCopyButtons(body);
        body.querySelectorAll("[data-toggle-agent]").forEach(button => {
            button.addEventListener("click", async () => {
                try {
                    const enabled = button.dataset.enabled !== "true";
                    await api(`/api/published-agents/${button.dataset.toggleAgent}/enabled`, {
                        method: "PATCH",
                        body: JSON.stringify({ enabled })
                    });
                    await loadPublishedList();
                } catch (error) {
                    showMessage(error.message, true);
                }
            });
        });
        body.querySelectorAll("[data-delete-agent]").forEach(button => {
            button.addEventListener("click", async () => {
                if (!confirm("确认删除这个发布工具？")) return;
                try {
                    await api(`/api/published-agents/${button.dataset.deleteAgent}`, { method: "DELETE" });
                    await loadPublishedList();
                } catch (error) {
                    showMessage(error.message, true);
                }
            });
        });
    }

    async function initPublishedNew() {
        state.templates = await api("/api/templates");
        const select = document.getElementById("publishTemplateId");
        select.innerHTML = state.templates.map(t => `<option value="${t.id}">${html(t.name)}</option>`).join("");
        const selectedTemplateId = new URLSearchParams(location.search).get("templateId");
        if (selectedTemplateId) select.value = selectedTemplateId;
        select.addEventListener("change", renderPublishTemplatePreview);
        renderPublishTemplatePreview();

        document.getElementById("publishForm").addEventListener("submit", async event => {
            event.preventDefault();
            clearMessage();
            try {
                const payload = {
                    templateId: select.value,
                    serviceGroup: document.getElementById("publishServiceGroup").value,
                    toolName: document.getElementById("publishToolName").value,
                    description: document.getElementById("publishDescription").value,
                    parameterSchemaJson: document.getElementById("publishSchema").value,
                    enabled: document.getElementById("publishEnabled").checked
                };
                await api("/api/published-agents", { method: "POST", body: JSON.stringify(payload) });
                location.href = "/published-agents";
            } catch (error) {
                showMessage(error.message, true);
            }
        });
    }

    async function renderPublishTemplatePreview() {
        const templateId = document.getElementById("publishTemplateId").value;
        const preview = document.getElementById("publishTemplatePreview");
        if (!templateId) {
            preview.innerHTML = `<p>暂无模板可发布。</p>`;
            return;
        }
        const template = await api(`/api/templates/${templateId}`);
        preview.innerHTML = `
            <h2>${html(template.name)}</h2>
            <p>${html(template.description || "")}</p>
            <dl class="details">
                <dt>步骤数</dt><dd>${html(template.steps.length)}</dd>
                <dt>输出要求</dt><dd>${html(template.outputSpec || "")}</dd>
                <dt>工具白名单</dt><dd><div class="tag-list">${[...new Set(template.steps.flatMap(step => step.allowedToolKeys || []))].map(key => `<code>${html(key)}</code>`).join("")}</div></dd>
            </dl>
        `;
    }

    async function initRunsNew() {
        state.publishedAgents = (await api("/api/published-agents")).filter(agent => agent.enabled);
        const select = document.getElementById("runTool");
        select.innerHTML = state.publishedAgents.map(tool => `
            <option value="${html(tool.serviceGroup)}::${html(tool.toolName)}">${html(tool.serviceGroup)}.${html(tool.toolName)}</option>
        `).join("");
        const selectedTool = new URLSearchParams(location.search).get("tool");
        if (selectedTool) {
            const option = state.publishedAgents.find(tool => `${tool.serviceGroup}.${tool.toolName}` === selectedTool);
            if (option) select.value = `${option.serviceGroup}::${option.toolName}`;
        } else {
            const defaultOption = state.publishedAgents.find(tool => `${tool.serviceGroup}.${tool.toolName}` === "math.calcAnalysis");
            if (defaultOption) select.value = `${defaultOption.serviceGroup}::${defaultOption.toolName}`;
        }
        select.addEventListener("change", renderSelectedRunTool);
        document.getElementById("loadRunExample").addEventListener("click", fillRunExample);
        document.getElementById("runSync").addEventListener("click", () => executeRun(false));
        document.getElementById("runAsync").addEventListener("click", () => executeRun(true));
        renderSelectedRunTool();
        renderRecentRuns(document.getElementById("recentRuns"));
    }

    function selectedRunTool() {
        const value = document.getElementById("runTool").value;
        if (!value) return null;
        const [serviceGroup, toolName] = value.split("::");
        return state.publishedAgents.find(tool => tool.serviceGroup === serviceGroup && tool.toolName === toolName);
    }

    function renderSelectedRunTool() {
        const tool = selectedRunTool();
        const box = document.getElementById("runToolPreview");
        if (!tool) {
            box.innerHTML = `<p>没有已启用的发布工具。请先发布并启用一个工具。</p>`;
            return;
        }
        box.innerHTML = `
            <h2><code>${html(tool.serviceGroup)}.${html(tool.toolName)}</code></h2>
            <p>${html(tool.description || "")}</p>
            <dl class="details">
                <dt>templateId</dt><dd>${html(tool.templateId)}</dd>
                <dt>parameterSchemaJson</dt><dd><pre>${html(pretty(tool.parameterSchemaJson || "{}"))}</pre></dd>
            </dl>
        `;
    }

    function fillRunExample() {
        const tool = selectedRunTool();
        if (!tool) return;
        const example = runExamples[`${tool.serviceGroup}.${tool.toolName}`] || {
            input: "请执行这个工具。",
            inputParams: {}
        };
        document.getElementById("runInput").value = example.input;
        document.getElementById("runParams").value = JSON.stringify(example.inputParams, null, 2);
    }

    async function executeRun(asyncMode) {
        clearMessage();
        const tool = selectedRunTool();
        if (!tool) {
            showMessage("没有可执行的发布工具。", true);
            return;
        }
        try {
            const payload = {
                serviceGroup: tool.serviceGroup,
                toolName: tool.toolName,
                input: document.getElementById("runInput").value,
                inputParams: JSON.parse(document.getElementById("runParams").value || "{}"),
                requestSource: "UI"
            };
            const path = asyncMode ? "/api/executor/executeByToolNameAsync" : "/api/executor/executeByToolNameSync";
            const result = await api(path, { method: "POST", body: JSON.stringify(payload) });
            saveRecentRun(result);
            const runId = result.runId;
            const box = document.getElementById("runSubmitResult");
            box.classList.remove("hidden");
            box.innerHTML = `
                <h2>${asyncMode ? "异步任务已提交" : "同步执行完成"}</h2>
                <dl class="details">
                    <dt>runId</dt><dd>${html(runId)} ${copyButton(runId)}</dd>
                    <dt>状态</dt><dd>${statusBadge(result.status)}</dd>
                    <dt>错误信息</dt><dd>${html(result.errorMessage || "")}</dd>
                </dl>
                ${result.finalResult ? `<pre>${html(pretty(result.finalResult))}</pre>` : ""}
                <p><a class="button primary" href="/runs/${runId}">查看执行详情</a></p>
            `;
            wireCopyButtons(box);
            renderRecentRuns(document.getElementById("recentRuns"));
            if (asyncMode) {
                setTimeout(() => location.href = `/runs/${runId}`, 700);
            }
        } catch (error) {
            showMessage(error.message, true);
        }
    }

    function renderRecentRuns(root) {
        if (!root) return;
        const items = recentRuns();
        if (!items.length) {
            root.innerHTML = `<p class="muted">暂无最近执行记录。</p>`;
            return;
        }
        root.innerHTML = items.map(item => `
            <a class="recent-run" href="/runs/${html(item.runId)}">
                <span>${html(item.runId)}</span>
                ${statusBadge(item.status)}
                <small>${html(fmtDate(item.createdAt))}</small>
            </a>
        `).join("");
    }

    async function loadRunDetail() {
        const runId = pathPart(1);
        const detail = await api(`/api/executor/details/${runId}`);
        document.getElementById("runSubtitle").textContent = `${detail.serviceGroup || ""}.${detail.toolName || ""} ${statusLabel(detail.status)}`;
        document.getElementById("runStats").innerHTML = renderRunStats(detail);
        document.getElementById("runDetail").innerHTML = renderRun(detail);
        wireCopyButtons(document.getElementById("runDetail"));
        if (detail.status === "RUNNING" || detail.status === "PENDING") {
            setTimeout(loadRunDetail, 1500);
        }
    }

    function renderRunStats(run) {
        const steps = run.steps || [];
        const thinkActs = steps.flatMap(step => step.thinkActs || []);
        const toolCalls = thinkActs.flatMap(think => think.toolCalls || []);
        return `
            ${statCard("状态", statusLabel(run.status), run.errorMessage || "当前执行")}
            ${statCard("步骤", steps.length, "工作流步骤")}
            ${statCard("ThinkAct", thinkActs.length, "Agent 轮次")}
            ${statCard("工具调用", toolCalls.length, "工具调用")}
        `;
    }

    function renderRun(run) {
        return `
            <section class="record">
                <h2>AgentRun ${statusBadge(run.status)}</h2>
                <dl class="details">
                    <dt>runId</dt><dd>${html(run.id)} ${copyButton(run.id)}</dd>
                    <dt>rootRunId</dt><dd>${html(run.rootRunId)}</dd>
                    <dt>template</dt><dd>${html(run.templateName)} (${html(run.templateId)})</dd>
                    <dt>publishedAgentId</dt><dd>${html(run.publishedAgentId || "")}</dd>
                    <dt>tool</dt><dd><code>${html(run.serviceGroup || "")}.${html(run.toolName || "")}</code></dd>
                    <dt>runDepth</dt><dd>${html(run.runDepth)}</dd>
                    <dt>startedAt</dt><dd>${html(fmtDate(run.startedAt))}</dd>
                    <dt>finishedAt</dt><dd>${html(fmtDate(run.finishedAt))}</dd>
                    <dt>errorMessage</dt><dd>${html(run.errorMessage || "")}</dd>
                </dl>
                <details open>
                    <summary>输入与最终结果</summary>
                    <h3>输入</h3>
                    <pre>${html(pretty({ userInput: run.userInput, inputParams: run.inputParamsJson }))}</pre>
                    <h3>最终结果</h3>
                    <pre>${html(pretty(run.finalResult || ""))}</pre>
                </details>
            </section>
            ${(run.steps || []).map(renderStep).join("")}
        `;
    }

    function renderStep(step) {
        return `
            <article class="record step">
                <h2>步骤 ${html(step.stepOrder)} · ${html(step.agentName)} ${statusBadge(step.status)}</h2>
                <p>${html(step.instruction || "")}</p>
                <dl class="details">
                    <dt>stepRunId</dt><dd>${html(step.id)} ${copyButton(step.id)}</dd>
                    <dt>modelName</dt><dd>${html(step.modelName || "")}</dd>
                    <dt>errorMessage</dt><dd>${html(step.errorMessage || "")}</dd>
                </dl>
                <details>
                    <summary>步骤输入与输出</summary>
                    <h3>agentInput</h3>
                    <pre>${html(pretty(step.agentInput || ""))}</pre>
                    <h3>stepResult</h3>
                    <pre>${html(pretty(step.stepResult || ""))}</pre>
                </details>
            </article>
            ${(step.thinkActs || []).map(renderThinkAct).join("")}
        `;
    }

    function renderThinkAct(think) {
        return `
            <article class="record think">
                <h2>ThinkAct 轮次 ${html(think.roundIndex)} ${statusBadge(think.status)}</h2>
                <dl class="details">
                    <dt>thinkActRecordId</dt><dd>${html(think.id)} ${copyButton(think.id)}</dd>
                    <dt>actionType</dt><dd>${html(think.actionType || "")}</dd>
                    <dt>actionSummary</dt><dd>${html(think.actionSummary || "")}</dd>
                    <dt>observation</dt><dd><pre>${html(pretty(think.observation || ""))}</pre></dd>
                </dl>
                <details>
                    <summary>模型输入与输出</summary>
                    <p class="muted">这里记录的是可调试输入输出，不是隐藏推理链；生产环境需要脱敏。</p>
                    <h3>modelInput</h3>
                    <pre>${html(pretty(think.modelInput || ""))}</pre>
                    <h3>modelOutput</h3>
                    <pre>${html(pretty(think.modelOutput || ""))}</pre>
                </details>
            </article>
            ${(think.toolCalls || []).map(renderToolCall).join("")}
        `;
    }

    function renderToolCall(tool) {
        return `
            <article class="record tool">
                <h2>工具调用 · ${html(tool.toolKey)} ${tool.terminable ? statusBadge("terminable") : ""}</h2>
                <dl class="details">
                    <dt>toolCallId</dt><dd>${html(tool.id)} ${copyButton(tool.id)}</dd>
                    <dt>serviceGroup</dt><dd>${html(tool.serviceGroup)}</dd>
                    <dt>toolName</dt><dd>${html(tool.toolName)}</dd>
                    <dt>childRunId</dt><dd>${tool.childRunId ? `<a href="/runs/${html(tool.childRunId)}">${html(tool.childRunId)}</a> ${copyButton(tool.childRunId)}` : ""}</dd>
                    <dt>errorMessage</dt><dd>${html(tool.errorMessage || "")}</dd>
                    <dt>calledAt</dt><dd>${html(fmtDate(tool.calledAt))}</dd>
                    <dt>finishedAt</dt><dd>${html(fmtDate(tool.finishedAt))}</dd>
                </dl>
                <details>
                    <summary>工具参数与结果</summary>
                    <h3>argumentsJson</h3>
                    <pre>${html(pretty(tool.argumentsJson || ""))}</pre>
                    <h3>resultJson</h3>
                    <pre>${html(pretty(tool.resultJson || ""))}</pre>
                </details>
            </article>
        `;
    }

    async function loadRunDetail() {
        const runId = pathPart(1);
        const detail = await api(`/api/executor/details/${runId}`);
        document.getElementById("runSubtitle").textContent = `${detail.serviceGroup || ""}.${detail.toolName || ""} ${statusLabel(detail.status)}`;
        document.getElementById("runStats").innerHTML = renderRunStats(detail);
        document.getElementById("runDetail").innerHTML = renderRun(detail);
        wireCopyButtons(document.getElementById("runDetail"));
        if (detail.status === "RUNNING" || detail.status === "PENDING") {
            setTimeout(loadRunDetail, 1500);
        }
    }

    function renderRunStats(run) {
        const steps = run.steps || [];
        const toolCalls = allToolCalls(run);
        return `
            ${statCard("状态", statusLabel(run.status), run.errorMessage || "当前执行")}
            ${statCard("步骤", steps.length, "Graph 节点")}
            ${statCard("模型轮次", (run.modelTurns || []).length, `已记录 ${run.totalModelCalls || 0} 次`)}
            ${statCard("工具调用", toolCalls.length, `已记录 ${run.totalToolCalls || 0} 次`)}
            ${statCard("子执行", (run.childRuns || []).length, "嵌套 Agent")}
        `;
    }

    function renderRun(run) {
        return `
            ${renderRunOverview(run)}
            ${renderGraphOverview(run)}
            ${renderInvocationSnapshot(run)}
            ${renderStepTimeline(run)}
            ${renderModelTurnTimeline(run)}
            ${renderToolCallTable(run)}
            ${renderChildRuns(run)}
            ${renderFinalResult(run)}
        `;
    }

    function renderRunOverview(run) {
        return `
            <section class="record detail-section">
                <h2>执行概览 ${statusBadge(run.status)}</h2>
                <dl class="details">
                    <dt>runId</dt><dd>${html(run.id)} ${copyButton(run.id)}</dd>
                    <dt>rootRunId</dt><dd>${html(run.rootRunId || "")}</dd>
                    <dt>parentRunId</dt><dd>${html(run.parentRunId || "")}</dd>
                    <dt>currentRunId</dt><dd>${html(run.currentRunId || "")}</dd>
                    <dt>template</dt><dd>${html(run.templateName || "")} <small class="muted">${html(run.templateId || "")}</small></dd>
                    <dt>tool</dt><dd><code>${html(run.serviceGroup || "")}.${html(run.toolName || "")}</code></dd>
                    <dt>requestSource</dt><dd>${html(run.requestSource || "")}</dd>
                    <dt>conversationId</dt><dd>${html(run.conversationId || "")}</dd>
                    <dt>uploadKey</dt><dd>${html(run.uploadKey || "")}</dd>
                    <dt>runDepth</dt><dd>${html(run.runDepth)}</dd>
                    <dt>startedAt</dt><dd>${html(fmtDate(run.startedAt))}</dd>
                    <dt>finishedAt</dt><dd>${html(fmtDate(run.finishedAt))}</dd>
                    <dt>errorMessage</dt><dd>${html(run.errorMessage || "")}</dd>
                </dl>
            </section>
        `;
    }

    function renderGraphOverview(run) {
        return `
            <section class="record detail-section">
                <h2>Graph 概览</h2>
                <dl class="details">
                    <dt>graphId</dt><dd>${html(run.graphId || "")}</dd>
                    <dt>graphVersion</dt><dd>${html(run.graphVersion || "")}</dd>
                    <dt>modelProvider</dt><dd>${html(run.modelProvider || "")}</dd>
                    <dt>modelName</dt><dd>${html(run.modelName || "")}</dd>
                    <dt>graphEvents</dt><dd>${html((run.graphEvents || []).length)}</dd>
                    <dt>totalModelCalls</dt><dd>${html(run.totalModelCalls || 0)}</dd>
                    <dt>totalToolCalls</dt><dd>${html(run.totalToolCalls || 0)}</dd>
                </dl>
                ${renderGraphEvents(run.graphEvents || [])}
            </section>
        `;
    }

    function renderInvocationSnapshot(run) {
        return `
            <section class="record detail-section">
                <h2>调用快照</h2>
                <pre>${html(pretty(run.invocationSnapshot || run.invocationSnapshotJson || {}))}</pre>
            </section>
        `;
    }

    function renderStepTimeline(run) {
        const steps = run.steps || [];
        return `
            <section class="record detail-section">
                <h2>步骤 / 节点时间线</h2>
                ${steps.length ? `<div class="timeline">${steps.map(renderStepTimelineItem).join("")}</div>` : `<p class="muted">暂无步骤记录。</p>`}
            </section>
        `;
    }

    function renderStepTimelineItem(step) {
        return `
            <article class="timeline-item step">
                <h3>步骤 ${html(step.stepOrder)} · ${html(step.agentName)} ${statusBadge(step.status)}</h3>
                <dl class="details compact-details">
                    <dt>stepRunId</dt><dd>${html(step.id)} ${copyButton(step.id)}</dd>
                    <dt>graphNodeId</dt><dd>${html(step.graphNodeId || "")}</dd>
                    <dt>modelName</dt><dd>${html(step.modelName || "")}</dd>
                    <dt>耗时</dt><dd>${html(durationText(step.durationMs))}</dd>
                    <dt>allowedToolsJson</dt><dd><pre>${html(pretty(step.allowedToolsJson || "[]"))}</pre></dd>
                    <dt>requiredToolsJson</dt><dd><pre>${html(pretty(step.requiredToolsJson || "[]"))}</pre></dd>
                    <dt>错误</dt><dd>${html(step.errorMessage || "")}</dd>
                </dl>
                <details>
                    <summary>步骤输入与结果</summary>
                    <h3>instruction</h3>
                    <pre>${html(pretty(step.instruction || ""))}</pre>
                    <h3>agentInput</h3>
                    <pre>${html(pretty(step.agentInput || ""))}</pre>
                    <h3>stepResult</h3>
                    <pre>${html(pretty(step.stepResult || ""))}</pre>
                    <h3>thinkActs</h3>
                    ${(step.thinkActs || []).map(renderThinkAct).join("") || `<p class="muted">暂无 ThinkAct 记录。</p>`}
                </details>
            </article>
        `;
    }

    function renderThinkAct(think) {
        return `
            <article class="record think compact-record">
                <h3>ThinkAct 轮次 ${html(think.roundIndex)} ${statusBadge(think.status)}</h3>
                <dl class="details compact-details">
                    <dt>thinkActRecordId</dt><dd>${html(think.id)} ${copyButton(think.id)}</dd>
                    <dt>actionType</dt><dd>${html(think.actionType || "")}</dd>
                    <dt>actionSummary</dt><dd>${html(think.actionSummary || "")}</dd>
                    <dt>toolCalls</dt><dd>${html((think.toolCalls || []).length)}</dd>
                </dl>
                <details>
                    <summary>模型输入 / 输出</summary>
                    <h3>modelInput</h3>
                    <pre>${html(pretty(think.modelInput || ""))}</pre>
                    <h3>modelOutput</h3>
                    <pre>${html(pretty(think.modelOutput || ""))}</pre>
                    <h3>observation</h3>
                    <pre>${html(pretty(think.observation || ""))}</pre>
                </details>
            </article>
        `;
    }

    function renderModelTurnTimeline(run) {
        const turns = run.modelTurns || [];
        return `
            <section class="record detail-section">
                <h2>模型轮次时间线</h2>
                ${turns.length ? `
                    <div class="table-wrap">
                        <table class="detail-table">
                            <thead><tr><th>轮次</th><th>步骤</th><th>节点</th><th>模型</th><th>状态</th><th>工具调用</th><th>结束原因</th><th>耗时</th><th>载荷</th></tr></thead>
                            <tbody>
                                ${turns.map(turn => `
                                    <tr>
                                        <td>${html(turn.roundIndex)}</td>
                                        <td>${html(turn.stepRunId || "")}</td>
                                        <td>${html(turn.graphNodeId || "")}</td>
                                        <td>${html(turn.modelName || "")}</td>
                                        <td>${statusBadge(turn.status)}</td>
                                        <td>${html(turn.hasToolCalls)}</td>
                                        <td>${html(turn.finishReason || "")}</td>
                                        <td>${html(durationText(turn.durationMs))}</td>
                                        <td>
                                            <details>
                                                <summary>JSON</summary>
                                                <h3>requestMessagesJson</h3><pre>${html(pretty(turn.requestMessagesJson || ""))}</pre>
                                                <h3>responseMessageJson</h3><pre>${html(pretty(turn.responseMessageJson || ""))}</pre>
                                                <h3>tokenUsageJson</h3><pre>${html(pretty(turn.tokenUsageJson || ""))}</pre>
                                            </details>
                                        </td>
                                    </tr>
                                `).join("")}
                            </tbody>
                        </table>
                    </div>
                ` : `<p class="muted">暂无模型轮次。</p>`}
            </section>
        `;
    }

    function renderToolCallTable(run) {
        const toolCalls = allToolCalls(run);
        return `
            <section class="record detail-section">
                <h2>工具调用表</h2>
                ${toolCalls.length ? `
                    <div class="table-wrap">
                        <table class="detail-table">
                            <thead><tr><th>工具</th><th>模型工具名</th><th>状态</th><th>耗时</th><th>子执行</th><th>错误</th><th>输入</th><th>输出</th></tr></thead>
                            <tbody>${toolCalls.map(renderToolCallRow).join("")}</tbody>
                        </table>
                    </div>
                ` : `<p class="muted">暂无工具调用记录。</p>`}
            </section>
        `;
    }

    function renderToolCallRow(tool) {
        return `
            <tr>
                <td><code>${html(tool.toolKey)}</code>${tool.terminable ? ` ${statusBadge("terminable")}` : ""}</td>
                <td>${html(tool.modelToolName || "")}</td>
                <td>${statusBadge(tool.status)}</td>
                <td>${html(durationText(tool.durationMs))}</td>
                <td>${tool.childRunId ? `<a href="/runs/${html(tool.childRunId)}">${html(tool.childRunId)}</a>` : ""}</td>
                <td>${html(tool.errorMessage || "")}</td>
                <td><pre>${html(pretty(tool.toolInputJson || tool.argumentsJson || ""))}</pre></td>
                <td><pre>${html(pretty(tool.toolOutputJson || tool.resultJson || ""))}</pre></td>
            </tr>
        `;
    }

    function renderChildRuns(run) {
        const children = run.childRuns || [];
        return `
            <section class="record detail-section">
                <h2>子执行</h2>
                ${children.length ? `
                    <div class="table-wrap">
                        <table class="detail-table">
                            <thead><tr><th>执行</th><th>工具</th><th>深度</th><th>状态</th><th>工具调用</th><th>最终结果</th><th>错误</th></tr></thead>
                            <tbody>
                                ${children.map(child => `
                                    <tr>
                                        <td><a href="/runs/${html(child.id)}">${html(child.id)}</a></td>
                                        <td><code>${html(child.serviceGroup || "")}.${html(child.toolName || "")}</code></td>
                                        <td>${html(child.runDepth)}</td>
                                        <td>${statusBadge(child.status)}</td>
                                        <td>${html(child.toolCallId || "")}</td>
                                        <td><pre>${html(pretty(child.finalResult || ""))}</pre></td>
                                        <td>${html(child.errorMessage || "")}</td>
                                    </tr>
                                `).join("")}
                            </tbody>
                        </table>
                    </div>
                ` : `<p class="muted">暂无子执行。</p>`}
            </section>
        `;
    }

    function renderFinalResult(run) {
        return `
            <section class="record detail-section">
                <h2>最终结果</h2>
                ${run.errorMessage ? `<p class="muted">错误：${html(run.errorMessage)}</p>` : ""}
                <pre>${html(pretty(run.finalResult || ""))}</pre>
            </section>
        `;
    }

    function renderGraphEvents(events) {
        if (!events.length) {
            return `<p class="muted">暂无 Graph 事件。</p>`;
        }
        return `
            <div class="timeline">
                ${events.map(event => `
                    <article class="timeline-item graph">
                        <h3>${html(event.graphNodeId || "")} ${html(event.eventType || "")}</h3>
                        <dl class="details compact-details">
                            <dt>eventId</dt><dd>${html(event.id)} ${copyButton(event.id)}</dd>
                            <dt>createdAt</dt><dd>${html(fmtDate(event.createdAt))}</dd>
                            <dt>checkpointId</dt><dd>${html(event.checkpointId || "")}</dd>
                            <dt>错误</dt><dd>${html(event.errorMessage || "")}</dd>
                        </dl>
                        <details>
                            <summary>状态 JSON</summary>
                            <h3>stateBeforeJson</h3><pre>${html(pretty(event.stateBeforeJson || ""))}</pre>
                            <h3>stateDeltaJson</h3><pre>${html(pretty(event.stateDeltaJson || ""))}</pre>
                            <h3>stateAfterJson</h3><pre>${html(pretty(event.stateAfterJson || ""))}</pre>
                        </details>
                    </article>
                `).join("")}
            </div>
        `;
    }

    function allToolCalls(run) {
        if (Array.isArray(run.toolCalls) && run.toolCalls.length) {
            return run.toolCalls;
        }
        return (run.steps || [])
            .flatMap(step => step.thinkActs || [])
            .flatMap(think => think.toolCalls || []);
    }

    function durationText(value) {
        return value === null || value === undefined ? "" : `${value} ms`;
    }

    async function start() {
        try {
            if (page === "home") await initHome();
            if (page === "templates-list") await loadTemplatesList();
            if (page === "templates-new") await initTemplateNew();
            if (page === "template-detail") await loadTemplateDetail();
            if (page === "published-list") await loadPublishedList();
            if (page === "published-new") await initPublishedNew();
            if (page === "runs-new") await initRunsNew();
            if (page === "run-detail") {
                document.getElementById("refreshRun").addEventListener("click", loadRunDetail);
                await loadRunDetail();
            }
        } catch (error) {
            showMessage(error.message, true);
        }
    }

    start();
})();
