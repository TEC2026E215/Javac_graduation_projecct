document.addEventListener("DOMContentLoaded", () => {
    const form = document.getElementById("review_input");
    if (!form) return;

    form.addEventListener("submit", async (e) => {
        e.preventDefault();

        const salaryRaw = document.getElementById("starting_salary").value.trim();
        const payload = {
            company: document.getElementById("company").value.trim(),
            industry: document.getElementById("industry").value,
            location: document.getElementById("location").value.trim(),
            startingSalary: salaryRaw ? Number(salaryRaw) : null,
            phase: document.getElementById("phase").value,
            place: document.getElementById("place").value,
            interviewDetail: document.getElementById("interview_detail").value.trim(),
            interviewContent: document.getElementById("interview_content").value.trim(),
            advice: document.getElementById("advice").value.trim()
        };

        try {
            const response = await fetch("/api/reviews", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify(payload)
            });

            const result = await response.json();
            alert(result.message);

            if (response.ok && result.success) {
                window.location.href = "review_list.html";
            }
        } catch (error) {
            console.error("送信エラー:", error);
            alert("通信エラーが発生しました。");
        }
    });
});
