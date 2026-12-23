"""The order in which the two agents work, as a LangGraph graph."""

from typing import TypedDict
from uuid import UUID

from langgraph.graph import END, START, StateGraph
from langgraph.graph.state import CompiledStateGraph

from app.agents.answerer import AnswerAgent, GroundedAnswer
from app.agents.retriever import Retrieval, RetrieverAgent
from app.schemas.chat import ChatTurn


class FlowState(TypedDict, total=False):
    question: str
    user_id: UUID
    document_id: UUID | None
    history: list[ChatTurn]
    retrieval: Retrieval
    answer: GroundedAnswer | None


def build_flow(retriever: RetrieverAgent, answerer: AnswerAgent) -> CompiledStateGraph:
    def retrieve(state: FlowState) -> FlowState:
        retrieval = retriever.retrieve(
            state["question"], state["user_id"], state["document_id"], state["history"]
        )
        return {"retrieval": retrieval}

    def answer(state: FlowState) -> FlowState:
        return {"answer": answerer.answer(state["question"], state["retrieval"])}

    def has_evidence(state: FlowState) -> str:
        return "answer_agent" if state["retrieval"].chunks else END

    graph = StateGraph(FlowState)
    graph.add_node("retriever_agent", retrieve)
    graph.add_node("answer_agent", answer)
    graph.add_edge(START, "retriever_agent")
    graph.add_conditional_edges("retriever_agent", has_evidence, ["answer_agent", END])
    graph.add_edge("answer_agent", END)
    return graph.compile()
