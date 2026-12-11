document.addEventListener("submit", (event) => {
    const form = event.target;
    if (form instanceof HTMLFormElement && form.dataset.confirm
        && !window.confirm(form.dataset.confirm)) {
        event.preventDefault();
    }
});

const bulkDecisionForm = document.getElementById("bulk-decision-form");
if (bulkDecisionForm instanceof HTMLFormElement) {
    const approvalCheckboxes = Array.from(bulkDecisionForm.querySelectorAll(".approval-bulk-item"));
    const selectAllApprovals = document.getElementById("select-all-approvals");
    const selectedCount = document.getElementById("bulk-selected-count");
    const selectionMessage = document.getElementById("bulk-selection-message");
    const remarksField = document.getElementById("bulk-remarks");
    const decisionButtons = Array.from(bulkDecisionForm.querySelectorAll("button[name='decision']"));

    const updateSelection = () => {
        clearSelectionMessage();
        const selected = approvalCheckboxes.filter((checkbox) => checkbox.checked);
        if (selectedCount) {
            selectedCount.textContent = String(selected.length);
        }
        decisionButtons.forEach((button) => {
            button.disabled = selected.length === 0;
        });
        if (selectAllApprovals instanceof HTMLInputElement) {
            selectAllApprovals.checked = approvalCheckboxes.length > 0
                && selected.length === approvalCheckboxes.length;
            selectAllApprovals.indeterminate = selected.length > 0
                && selected.length < approvalCheckboxes.length;
            selectAllApprovals.disabled = approvalCheckboxes.length === 0;
        }
    };

    const showSelectionMessage = (message) => {
        if (selectionMessage) {
            selectionMessage.textContent = message;
            selectionMessage.classList.remove("visually-hidden");
            selectionMessage.classList.add("text-danger");
        }
    };

    const clearSelectionMessage = () => {
        if (selectionMessage) {
            selectionMessage.textContent = "";
            selectionMessage.classList.add("visually-hidden");
            selectionMessage.classList.remove("text-danger");
        }
    };

    approvalCheckboxes.forEach((checkbox) => checkbox.addEventListener("change", updateSelection));
    if (remarksField instanceof HTMLTextAreaElement) {
        remarksField.addEventListener("input", clearSelectionMessage);
    }
    if (selectAllApprovals instanceof HTMLInputElement) {
        selectAllApprovals.addEventListener("change", () => {
            approvalCheckboxes.forEach((checkbox) => {
                checkbox.checked = selectAllApprovals.checked;
            });
            updateSelection();
        });
    }

    bulkDecisionForm.addEventListener("submit", (event) => {
        if (bulkDecisionForm.dataset.submitted === "true") {
            event.preventDefault();
            return;
        }
        const submitter = event.submitter;
        if (!(submitter instanceof HTMLButtonElement) || submitter.name !== "decision") {
            event.preventDefault();
            return;
        }
        const selected = approvalCheckboxes.filter((checkbox) => checkbox.checked);
        if (selected.length === 0) {
            event.preventDefault();
            showSelectionMessage("Select at least one pending approval.");
            return;
        }
        const decision = submitter.value;
        const remarks = remarksField instanceof HTMLTextAreaElement ? remarksField.value.trim() : "";
        if (decision === "REJECTED" && remarks.length === 0) {
            event.preventDefault();
            showSelectionMessage("Enter the shared rejection reason before rejecting selected tickets.");
            if (remarksField instanceof HTMLTextAreaElement) {
                remarksField.focus();
            }
            return;
        }

        const references = selected.map((checkbox) => checkbox.dataset.ticketReference || "Ticket");
        const action = decision === "REJECTED" ? "reject" : "approve";
        const confirmation = `Confirm ${action} for ${selected.length} selected ticket(s)?\n\n`
            + `${references.map((reference) => `- ${reference}`).join("\n")}\n\n`
            + "Each ticket will be revalidated and processed independently. Invalid or stale items will be reported separately.";
        if (!window.confirm(confirmation)) {
            event.preventDefault();
            return;
        }
        bulkDecisionForm.dataset.submitted = "true";
        window.setTimeout(() => {
            decisionButtons.forEach((button) => {
                button.disabled = true;
            });
        }, 0);
    });

    updateSelection();
}
