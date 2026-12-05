"""Offline checks of preprocessing and rejecting unsupported/corrupted output."""
import copy
import unittest

import quiz_validation


class QuizValidationTests(unittest.TestCase):
    def setUp(self):
        self.paragraphs, self.numbered = quiz_validation.prepare_passage(
            "Anh gánh tre\r\nvề nhà.\r\n\r\nBụt giúp anh vì anh thật thà.")
        self.selected = {"question": "Vì sao Bụt giúp anh?", "answer_span": "anh thật thà",
                         "evidence": {"paragraph": 2, "quote": "Bụt giúp anh vì anh thật thà."}}
        self.quiz = {"question": self.selected["question"],
                     "options": ["anh thật thà", "anh giàu", "anh khóc", "anh xin tre"],
                     "correct_index": 0, "explanation": "Đoạn hai nêu rõ lý do.",
                     "evidence": copy.deepcopy(self.selected["evidence"])}

    def test_wrapped_lines_and_paragraphs(self):
        self.assertEqual(self.paragraphs[0]["text"], "Anh gánh tre về nhà.")
        self.assertEqual(len(self.paragraphs), 2)
        self.assertIn("[2] Bụt", self.numbered)

    def test_chunk_keeps_original_location(self):
        paragraphs, _ = quiz_validation.prepare_passage("một hai\n\nba bốn\n\nnăm sáu", start=2, max_units=2)
        self.assertEqual(paragraphs, [{"id": 1, "source_paragraph": 2, "text": "ba bốn"}])
        with self.assertRaises(ValueError):
            quiz_validation.prepare_passage("một hai ba", max_units=2)

    def test_valid_contract(self):
        quiz_validation.check_selection(self.selected, self.paragraphs)
        quiz_validation.check_quiz(self.quiz, self.selected, self.paragraphs)

    def test_wrong_paragraph_and_invented_quote_rejected(self):
        for evidence in ({"paragraph": 1, "quote": self.selected["evidence"]["quote"]},
                         {"paragraph": 2, "quote": "Bụt giúp anh vì anh giàu."},
                         {"paragraph": True, "quote": "Anh"}):
            with self.assertRaises(ValueError):
                quiz_validation.check_evidence(evidence, self.paragraphs)

    def test_answer_drift_rejected(self):
        self.quiz["options"][0] = "anh khóc nhiều"
        with self.assertRaises(ValueError):
            quiz_validation.check_quiz(self.quiz, self.selected, self.paragraphs)

    def test_duplicate_options_and_boolean_index_rejected(self):
        for change in ({"options": ["anh thật thà", "Anh thật thà", "c", "d"]},
                       {"correct_index": True}):
            with self.assertRaises(ValueError):
                quiz_validation.check_quiz(dict(self.quiz, **change), self.selected, self.paragraphs)

    def test_abstention_or_partial_json_rejected(self):
        for content in ("INSUFFICIENT_PASSAGE", '{"question":', "", "[]"):
            with self.assertRaises(ValueError):
                quiz_validation.parse_result(content)

    def test_changed_evidence_rejected_even_when_verbatim(self):
        self.quiz["evidence"]["quote"] = "anh thật thà"
        with self.assertRaises(ValueError):
            quiz_validation.check_quiz(self.quiz, self.selected, self.paragraphs)


if __name__ == "__main__":
    unittest.main()
