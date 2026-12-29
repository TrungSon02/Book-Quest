"""Offline checks of preprocessing and rejecting unsupported/corrupted output."""
import io
import json
import threading
import unittest
from collections import deque
from email.message import Message
from http.client import HTTPConnection
from http.server import ThreadingHTTPServer
from unittest.mock import patch

import fosta_api
import quiz_server
import quiz_validation


class QuizValidationTests(unittest.TestCase):
    def setUp(self):
        self.paragraphs, self.numbered = quiz_validation.prepare_passage(
            "Anh gánh tre\r\nvề nhà.\r\n\r\nBụt giúp anh vì anh thật thà.")
        self.quiz = {"question": "Vì sao Bụt giúp anh?",
                     "options": ["anh thật thà", "anh giàu", "anh khóc", "anh xin tre"],
                     "correct_index": 0, "explanation": "Đoạn hai nêu rõ lý do.",
                     "evidence": {"paragraph": 2, "quote": "Bụt giúp anh vì anh thật thà."}}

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
        quiz_validation.check_quiz(self.quiz, self.paragraphs)

    def test_wrong_paragraph_and_invented_quote_rejected(self):
        for evidence in ({"paragraph": 1, "quote": self.quiz["evidence"]["quote"]},
                         {"paragraph": 2, "quote": "Bụt giúp anh vì anh giàu."},
                         {"paragraph": True, "quote": "Anh"}):
            with self.assertRaises(ValueError):
                quiz_validation.check_evidence(evidence, self.paragraphs)

    def test_answer_drift_rejected(self):
        for answer in ("anh khóc nhiều", "h thật"):
            self.quiz["options"][0] = answer
            with self.assertRaises(ValueError):
                quiz_validation.check_quiz(self.quiz, self.paragraphs)

    def test_answer_sentence_capitalization_and_final_period(self):
        self.quiz["options"][0] = "Anh thật thà."
        quiz_validation.check_quiz(self.quiz, self.paragraphs)

    def test_duplicate_options_and_boolean_index_rejected(self):
        for change in ({"options": ["anh thật thà", "Anh thật thà", "c", "d"]},
                       {"correct_index": True}):
            with self.assertRaises(ValueError):
                quiz_validation.check_quiz(dict(self.quiz, **change), self.paragraphs)

    def test_abstention_or_partial_json_rejected(self):
        for content in ("INSUFFICIENT_PASSAGE", '{"question":', "", "[]"):
            with self.assertRaises(ValueError):
                quiz_validation.parse_result(content)

    def test_long_explanation_rejected(self):
        self.quiz["explanation"] = "long " * 41
        with self.assertRaises(ValueError):
            quiz_validation.check_quiz(self.quiz, self.paragraphs)

    def test_short_final_passage_uses_one_grounded_completion(self):
        passage = "\n\n".join(p["text"] for p in self.paragraphs)
        class TestHandler(quiz_server.Handler):
            fosta_key = "test-key"
            generation_starts = deque()

        with (patch.object(quiz_server, "complete", return_value=(json.dumps(self.quiz), "priority")) as call,
              ThreadingHTTPServer(("127.0.0.1", 0), TestHandler) as server):
            thread = threading.Thread(target=server.serve_forever)
            thread.start()
            connection = HTTPConnection(*server.server_address, timeout=5)
            try:
                connection.request("POST", "/generate", json.dumps({"passage": passage}),
                                   headers={"Content-Type": "application/json"})
                response = connection.getresponse()
                self.assertEqual(response.status, 200)
                result = json.load(response)
            finally:
                connection.close()
                server.shutdown()
                thread.join()
        call.assert_called_once()
        self.assertIn(self.numbered, call.call_args.args[0])
        self.assertEqual(call.call_args.args[2].effort, "medium")
        self.assertEqual(result["options"][result["correctIndex"]], "anh thật thà")
        self.assertTrue(result["questionId"])

    def test_fast_sends_supported_reasoning_and_single_stream(self):
        reply = {"output": [{"type": "message", "content": [{"type": "output_text", "text": "ok"}]}]}
        event = json.dumps({"type": "response.completed", "response": reply})
        for effort in ("low", "medium"):
            response = io.BytesIO(f"data: {event}\n".encode())
            response.headers = Message()
            response.headers["Content-Type"] = "text/event-stream"
            with patch.object(fosta_api, "build_opener") as opener:
                opener.return_value.open.return_value = response
                options = fosta_api.FostaOptions(thinking=effort, service_tier="fast")
                self.assertEqual(fosta_api.complete("question", "test-key", options)[0], "ok")
                request = opener.return_value.open.call_args.args[0]
            payload = json.loads(request.data)
            self.assertEqual(request.full_url, fosta_api.FOSTA_BASE_URL + "/responses")
            self.assertEqual(payload["reasoning"], {"effort": effort})
            self.assertTrue(payload["stream"])
            self.assertFalse(payload["store"])
            self.assertEqual(payload["service_tier"], "priority")

    def test_none_is_rejected_locally_for_sol(self):
        with patch.object(fosta_api, "build_opener") as opener, self.assertRaises(ValueError):
            fosta_api.complete("question", "test-key", fosta_api.FostaOptions(thinking="none"))
        opener.assert_not_called()

    def test_excessive_streamed_output_is_stopped(self):
        text = "x" * (fosta_api.MAX_OUTPUT_CHARS // 2 + 1)
        event = json.dumps({"type": "response.output_text.delta", "delta": text})
        response = io.BytesIO(f"data: {event}\ndata: {event}\n".encode())
        response.headers = Message()
        response.headers["Content-Type"] = "text/event-stream"
        with self.assertRaisesRegex(fosta_api.FostaError, "output limit"):
            fosta_api.read_completion(response)


if __name__ == "__main__":
    unittest.main()
