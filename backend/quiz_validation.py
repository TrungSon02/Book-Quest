"""Prepare passages and validate the two quiz responses."""

import json
import re
import unicodedata


def prepare_passage(text, start=1, max_units=1500):
    """Blank lines delimit paragraphs; a single line break is a wrapped line.

    Units are whitespace-separated strings, NOT linguistic Vietnamese words.
    Keep source paragraph IDs alongside the IDs sent to the model.
    """
    text = unicodedata.normalize("NFC", text.replace("\r\n", "\n").replace("\r", "\n"))
    original = [" ".join(p.split()) for p in re.split(r"\n\s*\n", text.strip()) if p.strip()]
    if not original or not 1 <= start <= len(original) or max_units < 1:
        raise ValueError("Văn bản trống hoặc vị trí bắt đầu/giới hạn không hợp lệ.")
    selected, total = [], 0
    for source_id, paragraph in enumerate(original[start - 1:], start=start):
        units = len(paragraph.split())
        if selected and total + units > max_units:
            break
        if units > max_units:
            raise ValueError("Một đoạn vượt giới hạn. Hãy chia đoạn bằng dòng trống hoặc tăng --max-units.")
        selected.append({"id": len(selected) + 1, "source_paragraph": source_id, "text": paragraph})
        total += units
    numbered = "\n\n".join(f'[{p["id"]}] {p["text"]}' for p in selected)
    return selected, numbered


def parse_result(content):
    if not isinstance(content, str) or not content.strip():
        raise ValueError("Model chưa trả nội dung JSON.")
    content = content.strip()
    if content == "INSUFFICIENT_PASSAGE":
        raise ValueError("Model từ chối vì chưa đủ bằng chứng rõ ràng. Không tạo câu hỏi.")
    if content.startswith("```"):
        content = re.sub(r"\A```(?:json)?\s*", "", content)
        content = re.sub(r"\s*```\Z", "", content)
    result = json.loads(content)
    if not isinstance(result, dict):
        raise ValueError("Kết quả phải là một JSON object.")
    return result


def nonempty(value):
    return isinstance(value, str) and bool(value.strip())


def check_evidence(evidence, paragraphs):
    if not isinstance(evidence, dict):
        raise ValueError("Thiếu evidence.")
    number, quote = evidence.get("paragraph"), evidence.get("quote")
    texts = {p["id"]: p["text"] for p in paragraphs}
    if (type(number) is not int or number not in texts or not nonempty(quote)
            or quote not in texts[number] or len(quote.split()) > 80):
        raise ValueError("Trích dẫn không khớp nguyên văn/số đoạn hoặc dài quá 80 đơn vị.")


def check_selection(selected, paragraphs):
    check_evidence(selected.get("evidence"), paragraphs)
    if (not nonempty(selected.get("question")) or not nonempty(selected.get("answer_span"))
            or selected["answer_span"] not in selected["evidence"]["quote"]
            or len(selected["answer_span"].split()) > 20):
        raise ValueError("Câu hỏi trống, answer_span quá dài hoặc không nằm nguyên văn trong trích dẫn.")


def check_quiz(quiz, selected, paragraphs):
    check_evidence(quiz.get("evidence"), paragraphs)
    options, index = quiz.get("options"), quiz.get("correct_index")
    if (not nonempty(quiz.get("question")) or not nonempty(quiz.get("explanation"))
            or not isinstance(options, list) or len(options) != 4
            or not all(nonempty(option) for option in options)
            or len({" ".join(o.split()).casefold() for o in options}) != 4
            or type(index) is not int or index not in range(4)):
        raise ValueError("Câu hỏi không đủ bốn lựa chọn riêng biệt hoặc sai định dạng.")
    if quiz["evidence"] != selected["evidence"]:
        raise ValueError("Lượt 2 đã thay đổi bằng chứng của lượt 1.")
    if options[index] != selected["answer_span"]:
        raise ValueError("Đáp án đúng đã bị thay đổi so với answer_span đã đối chiếu.")
